package com.crossborder.procurement.service;

import com.crossborder.procurement.common.ApiException;
import com.crossborder.procurement.common.PageResponse;
import com.crossborder.procurement.domain.Attachment;
import com.crossborder.procurement.domain.Product;
import com.crossborder.procurement.domain.enums.AttachmentOwnerType;
import com.crossborder.procurement.domain.enums.ProductStatus;
import com.crossborder.procurement.repo.ProductRepository;
import com.crossborder.procurement.security.AuthUser;
import com.crossborder.procurement.web.dto.ProductDtos;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.util.List;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class ProductService {

    private final ProductRepository productRepository;
    private final AttachmentService attachmentService;
    private final NumberGenerator numberGenerator;
    private final AuditService auditService;
    private final Clock clock;

    @Transactional(readOnly = true)
    public PageResponse<ProductDtos.View> customerList(String q, String category, int page, int size) {
        Page<Product> result = productRepository.search(ProductStatus.PUBLISHED, blankToNull(q),
                blankToNull(category), PageRequest.of(Math.max(page, 0), clamp(size)));
        return PageResponse.of(result.map(this::view));
    }

    @Transactional(readOnly = true)
    public ProductDtos.View customerDetail(Long id) {
        Product product = productRepository.findByIdAndStatus(id, ProductStatus.PUBLISHED)
                .orElseThrow(() -> ApiException.notFound("商品不存在或已下架"));
        return view(product);
    }

    @Transactional(readOnly = true)
    public List<String> customerCategories() {
        return productRepository.findPublishedCategories();
    }

    @Transactional(readOnly = true)
    public PageResponse<ProductDtos.View> adminList(ProductStatus status, String q, int page, int size) {
        Page<Product> result = productRepository.search(status, blankToNull(q), null,
                PageRequest.of(Math.max(page, 0), clamp(size)));
        return PageResponse.of(result.map(this::view));
    }

    @Transactional(readOnly = true)
    public ProductDtos.View adminDetail(Long id) {
        return view(productRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("商品不存在")));
    }

    @Transactional
    public ProductDtos.View create(AuthUser staff, ProductDtos.SaveRequest request) {
        Product product = new Product();
        product.setProductNo(numberGenerator.next("PR"));
        product.setCreatedBy(staff.id());
        product.setStatus(ProductStatus.DRAFT);
        apply(product, request);
        product = productRepository.save(product);
        applyImage(product, request.imageAttachmentId(), staff);
        product = productRepository.save(product);
        auditService.log("PRODUCT_CREATE", "PRODUCT", product.getId(), null, view(product));
        return view(product);
    }

    @Transactional
    public ProductDtos.View update(AuthUser staff, Long id, ProductDtos.SaveRequest request) {
        Product product = productRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("商品不存在"));
        if (product.getStatus() == ProductStatus.ARCHIVED) {
            throw ApiException.conflict("PRODUCT_ARCHIVED", "已下架商品不能编辑，请重新发布或新建");
        }
        ProductDtos.View before = view(product);
        apply(product, request);
        applyImage(product, request.imageAttachmentId(), staff);
        product = productRepository.save(product);
        auditService.log("PRODUCT_UPDATE", "PRODUCT", id, before, view(product));
        return view(product);
    }

    @Transactional
    public ProductDtos.View publish(AuthUser staff, Long id) {
        Product product = productRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("商品不存在"));
        validateForPublish(product);
        product.setStatus(ProductStatus.PUBLISHED);
        if (product.getPublishedAt() == null) {
            product.setPublishedAt(clock.instant());
        }
        product = productRepository.save(product);
        auditService.log("PRODUCT_PUBLISH", "PRODUCT", id, null, view(product));
        return view(product);
    }

    @Transactional
    public ProductDtos.View archive(AuthUser staff, Long id) {
        Product product = productRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("商品不存在"));
        product.setStatus(ProductStatus.ARCHIVED);
        product = productRepository.save(product);
        auditService.log("PRODUCT_ARCHIVE", "PRODUCT", id, null, view(product));
        return view(product);
    }

    private void apply(Product product, ProductDtos.SaveRequest request) {
        product.setName(request.name().trim());
        product.setSubtitle(blankToNull(request.subtitle()));
        product.setDescription(request.description());
        product.setCategory(request.category().trim());
        product.setBrand(blankToNull(request.brand()));
        product.setSku(blankToNull(request.sku()));
        product.setSpec(request.spec());
        product.setUnit(request.unit().trim());
        product.setMoq(request.moq().setScale(2, RoundingMode.HALF_UP));
        product.setPriceAmount(request.priceAmount().setScale(4, RoundingMode.HALF_UP));
        product.setCurrency(request.currency().trim().toUpperCase());
        product.setPriceNote(blankToNull(request.priceNote()));
    }

    private void applyImage(Product product, Long newAttachmentId, AuthUser staff) {
        if (Objects.equals(product.getImageAttachmentId(), newAttachmentId)) {
            return;
        }
        if (newAttachmentId != null) {
            Attachment attachment = attachmentService.requireById(newAttachmentId);
            if (!attachment.getUploadedBy().equals(staff.id())) {
                throw ApiException.forbidden("无权使用他人上传的图片");
            }
            if (attachment.getOwnerType() == AttachmentOwnerType.TEMP) {
                attachmentService.bind(List.of(newAttachmentId), AttachmentOwnerType.PRODUCT,
                        product.getId(), staff);
            } else if (!(attachment.getOwnerType() == AttachmentOwnerType.PRODUCT
                    && product.getId().equals(attachment.getOwnerId()))) {
                throw ApiException.conflict("ATTACHMENT_ALREADY_BOUND", "图片已绑定到其他对象");
            }
        }
        product.setImageAttachmentId(newAttachmentId);
    }

    private void validateForPublish(Product product) {
        if (isBlank(product.getName()) || isBlank(product.getCategory())
                || isBlank(product.getSpec()) || isBlank(product.getUnit())) {
            throw ApiException.unprocessable("PRODUCT_INCOMPLETE", "请先补齐商品名称、分类、规格和单位");
        }
        if (product.getPriceAmount() == null || product.getPriceAmount().compareTo(BigDecimal.ZERO) < 0
                || product.getMoq() == null || product.getMoq().compareTo(BigDecimal.ZERO) <= 0) {
            throw ApiException.unprocessable("PRODUCT_PRICE_INVALID", "参考价格和 MOQ 必须有效");
        }
    }

    private ProductDtos.View view(Product product) {
        String imageUrl = product.getImageAttachmentId() == null ? null
                : attachmentService.publicUrl(product.getImageAttachmentId());
        return new ProductDtos.View(product.getId(), product.getProductNo(), product.getName(),
                product.getSubtitle(), product.getDescription(), product.getCategory(), product.getBrand(),
                product.getSku(), product.getSpec(), product.getUnit(), product.getMoq(),
                product.getPriceAmount(), product.getCurrency(), product.getPriceNote(),
                product.getImageAttachmentId(), imageUrl, product.getStatus().name(),
                product.getPublishedAt(), product.getUpdatedAt());
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private int clamp(int size) {
        return size <= 0 ? 20 : Math.min(size, 100);
    }
}
