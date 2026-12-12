package com.crossborder.procurement.service;

import com.crossborder.procurement.common.ApiException;
import com.crossborder.procurement.config.AppProperties;
import com.crossborder.procurement.domain.Attachment;
import com.crossborder.procurement.domain.GroupBuy;
import com.crossborder.procurement.domain.enums.AttachmentOwnerType;
import com.crossborder.procurement.domain.enums.GroupBuyStatus;
import com.crossborder.procurement.domain.enums.ProductStatus;
import com.crossborder.procurement.domain.enums.QuoteStatus;
import com.crossborder.procurement.repo.AttachmentRepository;
import com.crossborder.procurement.repo.DemandRepository;
import com.crossborder.procurement.repo.ExceptionCaseRepository;
import com.crossborder.procurement.repo.FollowUpOrderRepository;
import com.crossborder.procurement.repo.GroupBuyRepository;
import com.crossborder.procurement.repo.ProductRepository;
import com.crossborder.procurement.repo.QuoteRepository;
import com.crossborder.procurement.repo.QuoteShippingStandardRepository;
import com.crossborder.procurement.security.AuthUser;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

@Slf4j
@Service
@RequiredArgsConstructor
public class AttachmentService {

    private final AppProperties properties;
    private final AttachmentRepository attachmentRepository;
    private final DemandRepository demandRepository;
    private final QuoteRepository quoteRepository;
    private final FollowUpOrderRepository followUpOrderRepository;
    private final ExceptionCaseRepository exceptionCaseRepository;
    private final GroupBuyRepository groupBuyRepository;
    private final ProductRepository productRepository;
    private final QuoteShippingStandardRepository quoteShippingStandardRepository;

    private Path root;

    @PostConstruct
    void initialize() {
        try {
            root = Path.of(properties.getUpload().getDir()).toAbsolutePath().normalize();
            Files.createDirectories(root);
            log.info("Attachment storage directory: {}", root);
        } catch (IOException ex) {
            throw new IllegalStateException("无法创建附件存储目录: " + properties.getUpload().getDir(), ex);
        }
    }

    @Transactional
    public Attachment upload(MultipartFile file, AuthUser user) {
        if (file == null || file.isEmpty()) {
            throw ApiException.badRequest("FILE_EMPTY", "上传文件为空");
        }
        long max = properties.getUpload().getMaxSizeBytes();
        if (file.getSize() > max) {
            throw ApiException.badRequest("FILE_TOO_LARGE", "单文件不能超过 " + (max / 1024 / 1024) + "MB");
        }
        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException ex) {
            throw ApiException.badRequest("FILE_READ_FAILED", "无法读取上传文件");
        }
        DetectedType type = detect(bytes);
        if (type == null) {
            throw ApiException.badRequest("FILE_TYPE_NOT_ALLOWED",
                    "仅支持 JPG、PNG、WEBP 图片、PDF、DOCX、XLSX、PPTX 文件");
        }
        String original = sanitizeName(file.getOriginalFilename());
        String storedName = UUID.randomUUID().toString().replace("-", "") + type.extension();
        Path target = root.resolve(storedName).normalize();
        if (!target.startsWith(root)) {
            throw ApiException.badRequest("FILE_PATH_INVALID", "非法文件名");
        }
        try {
            Files.write(target, bytes);
        } catch (IOException ex) {
            throw new IllegalStateException("保存附件失败", ex);
        }
        Attachment attachment = new Attachment();
        attachment.setOwnerType(AttachmentOwnerType.TEMP);
        attachment.setOwnerId(0L);
        attachment.setFileName(original);
        attachment.setStoredName(storedName);
        attachment.setContentType(type.contentType());
        attachment.setSizeBytes(bytes.length);
        attachment.setSha256(sha256(bytes));
        attachment.setUploadedBy(user.id());
        try {
            return attachmentRepository.save(attachment);
        } catch (RuntimeException ex) {
            try {
                Files.deleteIfExists(target);
            } catch (IOException ignored) {
                // best effort cleanup
            }
            throw ex;
        }
    }

    /**
     * Seeds a demo image already owned by the target product. Used by the
     * optional demo data initializer; production uploads always go through
     * {@link #upload(MultipartFile, AuthUser)} and {@link #bind}.
     */
    @Transactional
    public Attachment storeDemoImage(byte[] bytes, String fileName, Long uploadedBy, Long productId) {
        DetectedType type = detect(bytes);
        if (type == null) {
            throw ApiException.badRequest("FILE_TYPE_NOT_ALLOWED", "演示图片格式不支持");
        }
        String storedName = UUID.randomUUID().toString().replace("-", "") + type.extension();
        Path target = root.resolve(storedName).normalize();
        try {
            Files.write(target, bytes);
        } catch (IOException ex) {
            throw new IllegalStateException("保存演示图片失败", ex);
        }
        Attachment attachment = new Attachment();
        attachment.setOwnerType(AttachmentOwnerType.PRODUCT);
        attachment.setOwnerId(productId);
        attachment.setFileName(fileName);
        attachment.setStoredName(storedName);
        attachment.setContentType(type.contentType());
        attachment.setSizeBytes(bytes.length);
        attachment.setSha256(sha256(bytes));
        attachment.setUploadedBy(uploadedBy);
        return attachmentRepository.save(attachment);
    }

    @Transactional
    public void bind(List<Long> attachmentIds, AttachmentOwnerType ownerType, Long ownerId, AuthUser user) {
        if (attachmentIds == null || attachmentIds.isEmpty()) {
            return;
        }
        int max = properties.getUpload().getMaxFiles();
        if (attachmentIds.size() > max) {
            throw ApiException.badRequest("TOO_MANY_FILES", "单个对象最多上传 " + max + " 个附件");
        }
        List<Attachment> attachments = attachmentRepository.findAllById(attachmentIds);
        if (attachments.size() != attachmentIds.size()) {
            throw ApiException.notFound("部分附件不存在");
        }
        for (Attachment attachment : attachments) {
            if (!attachment.getUploadedBy().equals(user.id())) {
                throw ApiException.forbidden("无权使用他人上传的附件");
            }
            if (attachment.getOwnerType() != AttachmentOwnerType.TEMP) {
                throw ApiException.conflict("ATTACHMENT_ALREADY_BOUND", "附件已绑定到其他业务对象");
            }
        }
        for (Attachment attachment : attachments) {
            attachment.setOwnerType(ownerType);
            attachment.setOwnerId(ownerId);
        }
        attachmentRepository.saveAll(attachments);
    }

    /**
     * Reconciles the attachment list of an owner: new TEMP uploads are bound,
     * existing attachments stay, and removed attachments are released back to
     * TEMP so the same object can be re-used or replaced later.
     */
    @Transactional
    public List<Attachment> sync(List<Long> attachmentIds, AttachmentOwnerType ownerType, Long ownerId,
                                 AuthUser user) {
        List<Long> desired = attachmentIds == null ? List.of()
                : attachmentIds.stream().filter(java.util.Objects::nonNull).distinct().toList();
        int max = properties.getUpload().getMaxFiles();
        if (desired.size() > max) {
            throw ApiException.badRequest("TOO_MANY_FILES", "单个对象最多上传 " + max + " 个附件");
        }
        List<Attachment> existing = attachmentRepository
                .findByOwnerTypeAndOwnerIdOrderByIdAsc(ownerType, ownerId);
        Set<Long> desiredIds = new HashSet<>(desired);
        List<Attachment> released = new ArrayList<>();
        for (Attachment attachment : existing) {
            if (!desiredIds.contains(attachment.getId())) {
                attachment.setOwnerType(AttachmentOwnerType.TEMP);
                attachment.setOwnerId(0L);
                released.add(attachment);
            }
        }
        if (!released.isEmpty()) {
            attachmentRepository.saveAll(released);
        }
        Set<Long> ownedIds = existing.stream().map(Attachment::getId).collect(java.util.stream.Collectors.toSet());
        List<Attachment> toBind = new ArrayList<>();
        for (Long id : desired) {
            if (ownedIds.contains(id)) {
                continue;
            }
            Attachment attachment = attachmentRepository.findById(id)
                    .orElseThrow(() -> ApiException.notFound("部分附件不存在"));
            if (!attachment.getUploadedBy().equals(user.id())) {
                throw ApiException.forbidden("无权使用他人上传的附件");
            }
            if (attachment.getOwnerType() != AttachmentOwnerType.TEMP) {
                throw ApiException.conflict("ATTACHMENT_ALREADY_BOUND", "附件已绑定到其他业务对象");
            }
            attachment.setOwnerType(ownerType);
            attachment.setOwnerId(ownerId);
            toBind.add(attachment);
        }
        if (!toBind.isEmpty()) {
            attachmentRepository.saveAll(toBind);
        }
        return attachmentRepository.findByOwnerTypeAndOwnerIdOrderByIdAsc(ownerType, ownerId);
    }

    public Attachment requireAuthorized(Long id, AuthUser user) {
        Attachment attachment = attachmentRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("附件不存在或无权访问"));
        if (user.isStaff()) {
            return attachment;
        }
        if (!canCustomerRead(attachment, user)) {
            throw ApiException.notFound("附件不存在或无权访问");
        }
        return attachment;
    }

    private boolean canCustomerRead(Attachment attachment, AuthUser user) {
        Long customerId = user.customerId();
        return switch (attachment.getOwnerType()) {
            case TEMP -> attachment.getUploadedBy().equals(user.id());
            case DEMAND -> demandRepository.findById(attachment.getOwnerId())
                    .map(demand -> demand.getCustomerId().equals(customerId)).orElse(false);
            case QUOTE -> quoteRepository.findById(attachment.getOwnerId())
                    .flatMap(quote -> demandRepository.findById(quote.getDemandId()))
                    .map(demand -> demand.getCustomerId().equals(customerId)).orElse(false);
            case SOURCING -> false;
            case PRODUCT -> productRepository.findById(attachment.getOwnerId())
                    .map(product -> product.getStatus() == ProductStatus.PUBLISHED).orElse(false);
            case FOLLOW_UP -> followUpOrderRepository.findById(attachment.getOwnerId())
                    .map(order -> order.getCustomerId().equals(customerId)).orElse(false);
            case EXCEPTION -> exceptionCaseRepository.findById(attachment.getOwnerId())
                    .map(item -> item.getCustomerId().equals(customerId)).orElse(false);
            case GROUP_BUY -> groupBuyRepository.findById(attachment.getOwnerId())
                    .map(GroupBuy::getStatus)
                    .map(status -> status != GroupBuyStatus.DRAFT).orElse(false);
            case QUOTE_SHIPPING_STANDARD -> quoteShippingStandardRepository.findById(attachment.getOwnerId())
                    .flatMap(standard -> quoteRepository.findById(standard.getQuoteId()))
                    .filter(quote -> quote.getStatus() == QuoteStatus.ACCEPTED)
                    .flatMap(quote -> demandRepository.findById(quote.getDemandId()))
                    .map(demand -> demand.getCustomerId().equals(customerId)).orElse(false);
        };
    }

    public Resource open(Long id, AuthUser user) {
        Attachment attachment = requireAuthorized(id, user);
        Path path = root.resolve(attachment.getStoredName()).normalize();
        if (!path.startsWith(root) || !Files.exists(path)) {
            throw ApiException.notFound("附件文件不存在");
        }
        return new FileSystemResource(path);
    }

    public Attachment requireById(Long id) {
        return attachmentRepository.findById(id).orElseThrow(() -> ApiException.notFound("附件不存在"));
    }

    public List<Attachment> list(AttachmentOwnerType ownerType, Long ownerId) {
        return attachmentRepository.findByOwnerTypeAndOwnerIdOrderByIdAsc(ownerType, ownerId);
    }

    public String publicUrl(Long id) {
        return "/api/attachments/" + id;
    }

    private String sanitizeName(String original) {
        String name = original == null ? "file" : original.replace("\\", "/");
        int slash = name.lastIndexOf('/');
        if (slash >= 0) {
            name = name.substring(slash + 1);
        }
        name = name.replaceAll("[\\p{Cntrl}]", "").trim();
        if (name.isEmpty()) {
            name = "file";
        }
        return name.length() > 200 ? name.substring(0, 200) : name;
    }

    private DetectedType detect(byte[] bytes) {
        if (bytes.length >= 3 && (bytes[0] & 0xFF) == 0xFF && (bytes[1] & 0xFF) == 0xD8
                && (bytes[2] & 0xFF) == 0xFF) {
            return new DetectedType("image/jpeg", ".jpg");
        }
        if (bytes.length >= 8 && (bytes[0] & 0xFF) == 0x89 && bytes[1] == 'P' && bytes[2] == 'N'
                && bytes[3] == 'G' && bytes[4] == 0x0D && bytes[5] == 0x0A && bytes[6] == 0x1A
                && bytes[7] == 0x0A) {
            return new DetectedType("image/png", ".png");
        }
        if (bytes.length >= 12 && bytes[0] == 'R' && bytes[1] == 'I' && bytes[2] == 'F' && bytes[3] == 'F'
                && bytes[8] == 'W' && bytes[9] == 'E' && bytes[10] == 'B' && bytes[11] == 'P') {
            return new DetectedType("image/webp", ".webp");
        }
        if (bytes.length >= 4 && bytes[0] == '%' && bytes[1] == 'P' && bytes[2] == 'D' && bytes[3] == 'F') {
            return new DetectedType("application/pdf", ".pdf");
        }
        if (bytes.length >= 4 && bytes[0] == 'P' && bytes[1] == 'K'
                && bytes[2] == 0x03 && bytes[3] == 0x04) {
            return detectOffice(bytes);
        }
        return null;
    }

    /**
     * Office Open XML files are ZIP containers. Only the container structure is
     * inspected (no extraction), so an uploaded archive cannot be expanded on
     * the server; accepted content types are limited to the three OOXML kinds.
     */
    private DetectedType detectOffice(byte[] bytes) {
        boolean contentTypes = false;
        boolean word = false;
        boolean excel = false;
        boolean powerpoint = false;
        int entries = 0;
        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(bytes))) {
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                entries++;
                if (entries > 500) {
                    return null;
                }
                String name = entry.getName();
                if ("[Content_Types].xml".equals(name)) {
                    contentTypes = true;
                } else if (name.startsWith("word/")) {
                    word = true;
                } else if (name.startsWith("xl/")) {
                    excel = true;
                } else if (name.startsWith("ppt/")) {
                    powerpoint = true;
                }
            }
        } catch (IOException ex) {
            return null;
        }
        if (!contentTypes) {
            return null;
        }
        if (word) {
            return new DetectedType(
                    "application/vnd.openxmlformats-officedocument.wordprocessingml.document", ".docx");
        }
        if (excel) {
            return new DetectedType(
                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", ".xlsx");
        }
        if (powerpoint) {
            return new DetectedType(
                    "application/vnd.openxmlformats-officedocument.presentationml.presentation", ".pptx");
        }
        return null;
    }

    private String sha256(byte[] bytes) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        } catch (Exception ex) {
            return "";
        }
    }

    private record DetectedType(String contentType, String extension) {
    }
}
