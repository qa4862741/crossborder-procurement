package com.crossborder.procurement.android.ui;

import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.OpenableColumns;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.PickVisualMediaRequest;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.crossborder.procurement.android.R;
import com.crossborder.procurement.android.data.ApiCallback;
import com.crossborder.procurement.android.data.ApiClient;
import com.crossborder.procurement.android.databinding.ActivityDemandCreateBinding;
import com.crossborder.procurement.android.databinding.ItemAttachmentThumbBinding;
import com.crossborder.procurement.android.databinding.ItemDemandProductBinding;
import com.crossborder.procurement.android.databinding.ItemReviewProductBinding;
import com.crossborder.procurement.android.model.Models;
import com.crossborder.procurement.android.util.ImageLoader;
import com.google.gson.Gson;

import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import okhttp3.MediaType;
import okhttp3.MultipartBody;
import okhttp3.RequestBody;

/**
 * New demand / edit demand: four-step mobile wizard.
 *
 * <p>01 Products &amp; quantity → 02 Delivery &amp; shipping → 03 Images &amp; files →
 * 04 Review detail. Each Next commits the current step, keeps every field in the
 * form state, and stores a local draft so the user can step back and forth
 * without losing information. The final step shows the review and submits from
 * the button directly below it.</p>
 */
public class DemandCreateActivity extends AppCompatActivity {

    private static final int STEP_COUNT = 4;
    private static final int STEP_PRODUCTS = 0;
    private static final int STEP_DELIVERY = 1;
    private static final int STEP_FILES = 2;
    private static final int STEP_REVIEW = 3;

    private static final int[] STEP_TITLES = {
            R.string.section_products, R.string.section_delivery,
            R.string.section_attachments, R.string.section_review
    };
    private static final int[] STEP_SUBTITLES = {
            R.string.step_products_subtitle, R.string.step_delivery_subtitle,
            R.string.step_files_subtitle, R.string.step_review_subtitle
    };

    private static final String DRAFT_PREFS = "demand_draft";
    private static final String DRAFT_KEY = "new_demand";

    /** Backend: app.upload.max-files = 9. Keep the two numbers in sync. */
    private static final int MAX_ATTACHMENTS = 9;
    private static final int MAX_PRODUCT_IMAGES = 3;
    /** Backend: app.upload.max-size-bytes = 10 MB per file. */
    private static final long MAX_FILE_BYTES = 10L * 1024 * 1024;

    private static final int STATE_UPLOADING = 0;
    private static final int STATE_DONE = 1;
    private static final int STATE_FAILED = 2;

    private static final String[] DOC_MIME_TYPES = {
            "application/pdf",
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            "application/vnd.openxmlformats-officedocument.presentationml.presentation"
    };

    private ActivityDemandCreateBinding binding;
    private final List<ProductRow> productRows = new ArrayList<>();
    private final List<AttachmentItem> attachments = new ArrayList<>();
    private AttachmentAdapter attachmentAdapter;
    private final String idempotencyKey = UUID.randomUUID().toString();
    private final Gson gson = new Gson();
    private final Handler saveHintHandler = new Handler(Looper.getMainLooper());
    private SharedPreferences draftPrefs;
    private long demandId;
    private boolean editMode;
    private int expectedVersionNo;
    private boolean loading;
    private boolean uploadInFlight;
    private String initialSnapshot;
    private int currentStep;
    private ProductRow pendingImageRow;

    private final androidx.activity.result.ActivityResultLauncher<PickVisualMediaRequest> imagePicker =
            registerForActivityResult(new ActivityResultContracts.PickMultipleVisualMedia(MAX_ATTACHMENTS), uris -> {
                if (uris != null && !uris.isEmpty()) {
                    onUrisPicked(uris);
                }
            });

    private final androidx.activity.result.ActivityResultLauncher<PickVisualMediaRequest> productImagesPicker =
            registerForActivityResult(new ActivityResultContracts.PickMultipleVisualMedia(MAX_PRODUCT_IMAGES), uris -> {
                ProductRow row = pendingImageRow;
                pendingImageRow = null;
                if (uris != null && !uris.isEmpty() && row != null) {
                    onProductUrisPicked(row, uris);
                }
            });

    private final androidx.activity.result.ActivityResultLauncher<String[]> filePicker =
            registerForActivityResult(new ActivityResultContracts.OpenMultipleDocuments(), uris -> {
                if (uris != null && !uris.isEmpty()) {
                    onUrisPicked(uris);
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // The wizard's footer actions must stay above the keyboard.
        getWindow().setSoftInputMode(
                android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        binding = ActivityDemandCreateBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        demandId = getIntent().getLongExtra("demandId", 0L);
        editMode = demandId > 0;
        draftPrefs = getSharedPreferences(DRAFT_PREFS, Context.MODE_PRIVATE);

        binding.formTitle.setText(editMode ? R.string.edit_demand : R.string.add_demand_title);
        binding.backButton.setOnClickListener(v -> previous());
        binding.cancelButton.setOnClickListener(v -> {
            if (editMode) {
                attemptClose();
            } else {
                saveDraftAndToast();
            }
        });
        binding.submitButton.setOnClickListener(v -> next());
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                previous();
            }
        });

        binding.uploadBox.setOnClickListener(v -> openImagePicker());
        binding.addFilesButton.setOnClickListener(v -> filePicker.launch(DOC_MIME_TYPES));
        View[] stepTabs = {binding.stepTab1, binding.stepTab2, binding.stepTab3, binding.stepTab4};
        for (int i = 0; i < stepTabs.length; i++) {
            final int target = i;
            stepTabs[i].setOnClickListener(v -> {
                if (target < currentStep) {
                    saveDraft(target);
                    showStep(target);
                    flashSaved();
                }
            });
        }
        binding.addProductButton.setVisibility(editMode ? View.GONE : View.VISIBLE);
        binding.addProductButton.setOnClickListener(v -> {
            addProductRow("", "", "", "");
            binding.formScroll.post(() -> binding.formScroll.fullScroll(View.FOCUS_DOWN));
        });

        setupAttachmentGrid();
        addProductRow("", "", "", "");

        if (editMode) {
            showStep(STEP_PRODUCTS);
            loadDemand();
        } else {
            boolean hasPrefill = getIntent().hasExtra("prefillTitle");
            if (hasPrefill) {
                clearDraft();
            }
            boolean restored = !hasPrefill && restoreDraft();
            if (!restored) {
                prefillFromProduct();
                showStep(STEP_PRODUCTS);
            }
            initialSnapshot = snapshot();
        }
        updateAttachmentSummary();
    }

    @Override
    protected void onDestroy() {
        saveHintHandler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }

    private void setupAttachmentGrid() {
        attachmentAdapter = new AttachmentAdapter(attachments, new AttachmentAdapter.Listener() {
            @Override
            public void onRemove(AttachmentItem item) {
                removeAttachment(item);
            }

            @Override
            public void onRetry(AttachmentItem item) {
                retryUpload(item);
            }
        });
        binding.attachmentGrid.setLayoutManager(new GridLayoutManager(this, 3));
        binding.attachmentGrid.setAdapter(attachmentAdapter);
    }

    private ProductRow addProductRow(String title, String spec, String quantity, String unit) {
        ItemDemandProductBinding row = ItemDemandProductBinding.inflate(
                LayoutInflater.from(this), binding.productRows, false);
        ProductRow productRow = new ProductRow(row);
        row.lineTitle.setText(title);
        row.lineSpec.setText(spec);
        row.lineQty.setText(quantity);
        row.lineUnit.setText(unit);
        row.removeButton.setOnClickListener(v -> removeProductRow(productRow));
        productRow.imageAdapter = new AttachmentAdapter(productRow.images, new AttachmentAdapter.Listener() {
            @Override
            public void onRemove(AttachmentItem item) {
                removeProductImage(productRow, item);
            }

            @Override
            public void onRetry(AttachmentItem item) {
                retryProductImage(productRow, item);
            }
        });
        row.productImageGrid.setLayoutManager(new GridLayoutManager(this, 3));
        row.productImageGrid.setAdapter(productRow.imageAdapter);
        row.productUploadBox.setOnClickListener(v -> pickProductImages(productRow));
        updateProductImageCount(productRow);
        clearErrorOnEdit(row.lineTitle);
        clearErrorOnEdit(row.lineBrand);
        clearErrorOnEdit(row.lineSpec);
        clearErrorOnEdit(row.lineQty);
        clearErrorOnEdit(row.lineDescription);

        android.widget.LinearLayout.LayoutParams params = new android.widget.LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.topMargin = dp(productRows.isEmpty() ? 0 : 24);
        binding.productRows.addView(row.getRoot(), params);
        productRows.add(productRow);
        updateProductLabels();
        return productRow;
    }

    private void removeProductRow(ProductRow row) {
        if (editMode || productRows.size() <= 1) {
            return;
        }
        binding.productRows.removeView(row.binding.getRoot());
        productRows.remove(row);
        updateProductLabels();
    }

    private void updateProductLabels() {
        boolean multiple = productRows.size() > 1;
        for (int i = 0; i < productRows.size(); i++) {
            ProductRow row = productRows.get(i);
            row.binding.lineLabel.setText(getString(R.string.product_n, i + 1));
            row.binding.productHeader.setVisibility(multiple ? View.VISIBLE : View.GONE);
            row.binding.removeButton.setVisibility(
                    !editMode && multiple ? View.VISIBLE : View.GONE);
        }
        binding.attachmentsFirstProduct.setVisibility(multiple ? View.VISIBLE : View.GONE);
    }

    private void pickProductImages(ProductRow row) {
        if (loading) {
            return;
        }
        if (row.images.size() >= MAX_PRODUCT_IMAGES) {
            showFormError(getString(R.string.error_attachment_limit, MAX_PRODUCT_IMAGES));
            return;
        }
        pendingImageRow = row;
        productImagesPicker.launch(new PickVisualMediaRequest.Builder()
                .setMediaType(ActivityResultContracts.PickVisualMedia.ImageOnly.INSTANCE)
                .build());
    }

    private void onProductUrisPicked(ProductRow row, List<Uri> uris) {
        int remaining = MAX_PRODUCT_IMAGES - row.images.size();
        if (remaining <= 0) {
            showFormError(getString(R.string.error_attachment_limit, MAX_PRODUCT_IMAGES));
            return;
        }
        boolean trimmed = false;
        int accepted = 0;
        for (Uri uri : uris) {
            if (accepted >= remaining) {
                trimmed = true;
                break;
            }
            if (addProductImageItem(row, uri)) {
                accepted++;
            }
        }
        if (trimmed) {
            showFormError(getString(R.string.error_attachment_limit, MAX_PRODUCT_IMAGES));
        }
    }

    private boolean addProductImageItem(ProductRow row, Uri uri) {
        String name = fileName(uri);
        String contentType = getContentResolver().getType(uri);
        if (!isSupportedImage(name, contentType)) {
            showFormError(getString(R.string.error_attachment_type));
            return false;
        }
        long size = sizeOf(uri);
        if (size > MAX_FILE_BYTES) {
            showFormError(getString(R.string.error_file_too_large));
            return false;
        }
        AttachmentItem item = new AttachmentItem();
        item.localUri = uri;
        item.fileName = name;
        item.contentType = contentType;
        item.sizeBytes = size;
        item.state = STATE_UPLOADING;
        row.images.add(item);
        row.imageAdapter.notifyItemInserted(row.images.size() - 1);
        updateProductImageCount(row);
        uploadProductImageItem(row, item);
        return true;
    }

    private void uploadProductImageItem(ProductRow row, AttachmentItem item) {
        try {
            byte[] bytes = readBytes(item.localUri);
            if (bytes.length > MAX_FILE_BYTES) {
                failProductImageItem(row, item, getString(R.string.error_file_too_large));
                return;
            }
            String contentType = item.contentType;
            if (contentType == null) {
                contentType = "image/jpeg";
            }
            RequestBody body = RequestBody.create(MediaType.parse(contentType), bytes);
            MultipartBody.Part part = MultipartBody.Part.createFormData("file", item.fileName, body);
            ApiClient.api().upload(part).enqueue(new ApiCallback<Models.Attachment>(this) {
                @Override
                public void onSuccess(Models.Attachment data) {
                    if (isFinishing() || isDestroyed()) {
                        return;
                    }
                    if (data == null || data.id == null) {
                        failProductImageItem(row, item, getString(R.string.error_file_upload));
                        return;
                    }
                    item.id = data.id;
                    item.remoteUrl = data.url;
                    item.contentType = data.contentType;
                    item.sizeBytes = data.sizeBytes;
                    item.state = STATE_DONE;
                    item.errorMessage = null;
                    refreshProductImage(row, item);
                }

                @Override
                public void onError(String message) {
                    failProductImageItem(row, item, message);
                }
            });
        } catch (Exception ex) {
            failProductImageItem(row, item, getString(R.string.error_file_upload));
        }
    }

    private void failProductImageItem(ProductRow row, AttachmentItem item, String message) {
        if (isFinishing() || isDestroyed()) {
            return;
        }
        item.state = STATE_FAILED;
        item.errorMessage = message;
        refreshProductImage(row, item);
        showFormError(message);
    }

    private void retryProductImage(ProductRow row, AttachmentItem item) {
        if (loading || item.state != STATE_FAILED) {
            return;
        }
        item.state = STATE_UPLOADING;
        item.errorMessage = null;
        refreshProductImage(row, item);
        hideFormError();
        uploadProductImageItem(row, item);
    }

    private void removeProductImage(ProductRow row, AttachmentItem item) {
        if (item.state == STATE_UPLOADING) {
            return;
        }
        int index = row.images.indexOf(item);
        if (index < 0) {
            return;
        }
        row.images.remove(index);
        row.imageAdapter.notifyItemRemoved(index);
        updateProductImageCount(row);
    }

    private void refreshProductImage(ProductRow row, AttachmentItem item) {
        int index = row.images.indexOf(item);
        if (index >= 0) {
            row.imageAdapter.notifyItemChanged(index);
        }
        updateProductImageCount(row);
    }

    private void updateProductImageCount(ProductRow row) {
        row.binding.productImageCount.setText(
                getString(R.string.product_images_count, row.images.size(), MAX_PRODUCT_IMAGES));
    }

    private boolean isSupportedImage(String name, String contentType) {
        if (contentType != null) {
            return "image/jpeg".equals(contentType) || "image/png".equals(contentType)
                    || "image/webp".equals(contentType);
        }
        String lower = name == null ? "" : name.toLowerCase(Locale.ROOT);
        return lower.endsWith(".jpg") || lower.endsWith(".jpeg")
                || lower.endsWith(".png") || lower.endsWith(".webp");
    }

    private void prefillFromProduct() {
        String title = getIntent().getStringExtra("prefillTitle");
        String brand = getIntent().getStringExtra("prefillBrand");
        String spec = getIntent().getStringExtra("prefillSpec");
        String unit = getIntent().getStringExtra("prefillUnit");
        String quantity = getIntent().getStringExtra("prefillQuantity");
        String description = getIntent().getStringExtra("prefillDescription");
        if (title != null) {
            productRows.get(0).binding.lineTitle.setText(title);
        }
        if (brand != null) {
            productRows.get(0).binding.lineBrand.setText(brand);
        }
        if (spec != null) {
            productRows.get(0).binding.lineSpec.setText(spec);
        }
        if (unit != null) {
            productRows.get(0).binding.lineUnit.setText(unit);
        }
        if (quantity != null) {
            productRows.get(0).binding.lineQty.setText(quantity);
        }
        if (description != null) {
            productRows.get(0).binding.lineDescription.setText(description);
        }
    }

    private void loadDemand() {
        setLoading(true);
        ApiClient.api().demand(demandId).enqueue(new ApiCallback<Models.DemandDetail>(this) {
            @Override
            public void onSuccess(Models.DemandDetail data) {
                setLoading(false);
                if (data == null || data.currentVersion == null) {
                    return;
                }
                Models.DemandVersion version = data.currentVersion;
                ProductRow row = productRows.get(0);
                row.binding.lineTitle.setText(version.title);
                row.binding.lineBrand.setText(version.brand);
                row.binding.lineSpec.setText(version.spec);
                row.binding.lineQty.setText(version.quantity == null ? ""
                        : version.quantity.stripTrailingZeros().toPlainString());
                row.binding.lineUnit.setText(version.unit);
                row.binding.lineDescription.setText(version.description);
                binding.countryInput.setText(version.destinationCountry);
                binding.cityInput.setText(version.destinationCity);
                binding.detailInput.setText(version.destinationDetail);
                binding.shippingInput.setText(version.shippingMethod);
                expectedVersionNo = data.currentVersionNo == null ? 1 : data.currentVersionNo;

                attachments.clear();
                if (data.attachments != null) {
                    for (Models.Attachment attachment : data.attachments) {
                        if (attachment == null || attachment.id == null) {
                            continue;
                        }
                        AttachmentItem item = new AttachmentItem();
                        item.id = attachment.id;
                        item.fileName = attachment.fileName;
                        item.contentType = attachment.contentType;
                        item.sizeBytes = attachment.sizeBytes;
                        item.remoteUrl = attachment.url;
                        item.state = STATE_DONE;
                        attachments.add(item);
                    }
                }
                attachmentAdapter.notifyDataSetChanged();
                updateAttachmentSummary();
                initialSnapshot = snapshot();
            }

            @Override
            public void onError(String message) {
                setLoading(false);
                showFormError(message);
            }
        });
    }

    private void attemptClose() {
        if (loading) {
            return;
        }
        if (!isDirty()) {
            finish();
            return;
        }
        new AlertDialog.Builder(this)
                .setTitle(R.string.discard_title)
                .setMessage(R.string.discard_message)
                .setPositiveButton(R.string.discard, (dialog, which) -> {
                    if (!editMode) {
                        clearDraft();
                    }
                    finish();
                })
                .setNegativeButton(R.string.keep_editing, null)
                .show();
    }

    private void next() {
        if (loading) {
            return;
        }
        if (currentStep == STEP_PRODUCTS && !validateProducts()) {
            return;
        }
        if (currentStep == STEP_DELIVERY && !validateDelivery()) {
            return;
        }
        if (currentStep == STEP_FILES && hasUploading()) {
            showFormError(getString(R.string.error_attachment_uploading));
            return;
        }
        if (currentStep < STEP_REVIEW) {
            saveDraft(currentStep + 1);
            showStep(currentStep + 1);
            flashSaved();
        } else {
            submit();
        }
    }

    private void previous() {
        if (loading) {
            return;
        }
        if (currentStep > STEP_PRODUCTS) {
            saveDraft(currentStep - 1);
            showStep(currentStep - 1);
            flashSaved();
        } else {
            attemptClose();
        }
    }

    private void showStep(int step) {
        currentStep = Math.max(STEP_PRODUCTS, Math.min(STEP_REVIEW, step));
        binding.stepProducts.setVisibility(currentStep == STEP_PRODUCTS ? View.VISIBLE : View.GONE);
        binding.stepDelivery.setVisibility(currentStep == STEP_DELIVERY ? View.VISIBLE : View.GONE);
        binding.stepFiles.setVisibility(currentStep == STEP_FILES ? View.VISIBLE : View.GONE);
        binding.stepReview.setVisibility(currentStep == STEP_REVIEW ? View.VISIBLE : View.GONE);

        binding.stepName.setText(STEP_TITLES[currentStep]);
        binding.stepSubtitle.setText(STEP_SUBTITLES[currentStep]);
        binding.cancelButton.setText(editMode ? R.string.cancel : R.string.save_draft);
        binding.stepProgress.setProgressCompat(
                Math.round((currentStep + 1) * 100f / STEP_COUNT), true);

        View[] tabs = {binding.stepTab1, binding.stepTab2, binding.stepTab3, binding.stepTab4};
        TextView[] numbers = {binding.stepNumber1, binding.stepNumber2,
                binding.stepNumber3, binding.stepNumber4};
        TextView[] labels = {binding.stepLabel1, binding.stepLabel2,
                binding.stepLabel3, binding.stepLabel4};
        int active = ContextCompat.getColor(this, R.color.flow_accent);
        int inactive = ContextCompat.getColor(this, R.color.flow_muted);
        for (int i = 0; i < tabs.length; i++) {
            boolean selected = i == currentStep;
            boolean done = i < currentStep;
            tabs[i].setBackgroundResource(selected
                    ? R.drawable.bg_flow_tab_active : R.drawable.bg_flow_tab);
            int color = selected || done ? active : inactive;
            numbers[i].setTextColor(color);
            labels[i].setTextColor(color);
            numbers[i].setTypeface(null, selected
                    ? android.graphics.Typeface.BOLD : android.graphics.Typeface.NORMAL);
            labels[i].setTypeface(null, selected
                    ? android.graphics.Typeface.BOLD : android.graphics.Typeface.NORMAL);
        }

        if (currentStep == STEP_REVIEW) {
            populateSummary();
        }
        updateSubmitLabel();
        hideFormError();
        binding.formScroll.post(() -> binding.formScroll.scrollTo(0, 0));
    }

    private void populateSummary() {
        binding.reviewProductsContainer.removeAllViews();
        for (ProductRow row : productRows) {
            ItemReviewProductBinding item = ItemReviewProductBinding.inflate(
                    LayoutInflater.from(this), binding.reviewProductsContainer, false);
            String productTitle = text(row.binding.lineTitle);
            String brand = text(row.binding.lineBrand);
            String model = text(row.binding.lineSpec);
            String qty = text(row.binding.lineQty);
            String unit = text(row.binding.lineUnit);
            String description = text(row.binding.lineDescription);
            item.reviewTitle.setText(productTitle.isEmpty() ? "-" : productTitle);
            item.reviewMeta.setText((brand.isEmpty() ? getString(R.string.no_brand) : brand)
                    + " · " + (model.isEmpty() ? "-" : model)
                    + " · " + (qty.isEmpty() ? "-" : qty)
                    + " " + (unit.isEmpty() ? getString(R.string.unit_pcs) : unit));
            if (description.isEmpty()) {
                item.reviewDescription.setVisibility(View.GONE);
            } else {
                item.reviewDescription.setText(description);
                item.reviewDescription.setVisibility(View.VISIBLE);
            }
            AttachmentItem firstImage = null;
            for (AttachmentItem image : row.images) {
                if (image.state == STATE_DONE) {
                    firstImage = image;
                    break;
                }
            }
            boolean hasImage = firstImage != null;
            item.reviewImage.setVisibility(hasImage ? View.VISIBLE : View.GONE);
            if (hasImage) {
                if (firstImage.localUri != null) {
                    Glide.with(this)
                            .load(firstImage.localUri)
                            .centerCrop()
                            .into(item.reviewImage);
                } else {
                    ImageLoader.load(item.reviewImage, firstImage.remoteUrl);
                }
            }
            binding.reviewProductsContainer.addView(item.getRoot());
        }

        StringBuilder destination = new StringBuilder();
        appendPart(destination, text(binding.countryInput));
        appendPart(destination, text(binding.cityInput));
        appendPart(destination, text(binding.detailInput));
        String shipping = text(binding.shippingInput);
        binding.summaryDestination.setText(getString(R.string.summary_destination) + ": "
                + (destination.length() == 0 ? "-" : destination.toString())
                + (shipping.isEmpty() ? "" : " · " + shipping));
        String files = getString(R.string.summary_attachments) + ": " + currentAttachmentIds().size();
        if (productRows.size() > 1) {
            files += " · " + getString(R.string.attachments_first_product);
        }
        binding.summaryFiles.setText(files);
    }

    private void appendPart(StringBuilder builder, String value) {
        if (value == null || value.isBlank()) {
            return;
        }
        if (builder.length() > 0) {
            builder.append(" / ");
        }
        builder.append(value);
    }

    private void flashSaved() {
        binding.saveHint.setVisibility(View.VISIBLE);
        binding.saveHint.setAlpha(1f);
        saveHintHandler.removeCallbacksAndMessages(null);
        saveHintHandler.postDelayed(() -> {
            if (binding.saveHint != null) {
                binding.saveHint.setVisibility(View.GONE);
            }
        }, 1400);
    }

    private void saveDraftAndToast() {
        saveDraft(currentStep);
        flashSaved();
        Toast.makeText(this, R.string.draft_saved, Toast.LENGTH_SHORT).show();
    }

    // ============================================================
    // local draft: every Next/Back keeps the entered information
    // ============================================================

    private void saveDraft(int step) {
        if (editMode || draftPrefs == null) {
            return;
        }
        DemandDraft draft = new DemandDraft();
        draft.step = step;
        for (ProductRow row : productRows) {
            ProductDraft product = new ProductDraft();
            product.title = text(row.binding.lineTitle);
            product.brand = text(row.binding.lineBrand);
            product.spec = text(row.binding.lineSpec);
            product.quantity = text(row.binding.lineQty);
            product.unit = text(row.binding.lineUnit);
            product.description = text(row.binding.lineDescription);
            if (row.images != null) {
                for (AttachmentItem image : row.images) {
                    if (image.state != STATE_DONE || image.id == null) {
                        continue;
                    }
                    AttachmentDraft file = new AttachmentDraft();
                    file.id = image.id;
                    file.fileName = image.fileName;
                    file.contentType = image.contentType;
                    file.remoteUrl = image.remoteUrl;
                    file.sizeBytes = image.sizeBytes;
                    product.images.add(file);
                }
            }
            draft.products.add(product);
        }
        draft.country = text(binding.countryInput);
        draft.city = text(binding.cityInput);
        draft.detail = text(binding.detailInput);
        draft.shipping = text(binding.shippingInput);
        for (AttachmentItem item : attachments) {
            if (item.state != STATE_DONE || item.id == null) {
                continue;
            }
            AttachmentDraft file = new AttachmentDraft();
            file.id = item.id;
            file.fileName = item.fileName;
            file.contentType = item.contentType;
            file.remoteUrl = item.remoteUrl;
            file.sizeBytes = item.sizeBytes;
            draft.attachments.add(file);
        }
        draftPrefs.edit().putString(DRAFT_KEY, gson.toJson(draft)).apply();
    }

    private boolean restoreDraft() {
        if (draftPrefs == null) {
            return false;
        }
        String json = draftPrefs.getString(DRAFT_KEY, null);
        if (json == null || json.isBlank()) {
            return false;
        }
        DemandDraft draft;
        try {
            draft = gson.fromJson(json, DemandDraft.class);
        } catch (RuntimeException ex) {
            clearDraft();
            return false;
        }
        if (draft == null || draft.products == null || draft.products.isEmpty()) {
            clearDraft();
            return false;
        }

        binding.productRows.removeAllViews();
        productRows.clear();
        for (ProductDraft product : draft.products) {
            ProductRow row = addProductRow(
                    product.title == null ? "" : product.title,
                    product.spec == null ? "" : product.spec,
                    product.quantity == null ? "" : product.quantity,
                    product.unit == null ? "" : product.unit);
            row.binding.lineBrand.setText(product.brand == null ? "" : product.brand);
            row.binding.lineDescription.setText(product.description == null ? "" : product.description);
            row.images.clear();
            if (product.images != null) {
                for (AttachmentDraft file : product.images) {
                    if (file == null || file.id == null) {
                        continue;
                    }
                    AttachmentItem image = new AttachmentItem();
                    image.id = file.id;
                    image.fileName = file.fileName;
                    image.contentType = file.contentType;
                    image.remoteUrl = file.remoteUrl;
                    image.sizeBytes = file.sizeBytes;
                    image.state = STATE_DONE;
                    row.images.add(image);
                }
            }
            row.imageAdapter.notifyDataSetChanged();
            updateProductImageCount(row);
        }
        binding.countryInput.setText(draft.country == null ? "" : draft.country);
        binding.cityInput.setText(draft.city == null ? "" : draft.city);
        binding.detailInput.setText(draft.detail == null ? "" : draft.detail);
        binding.shippingInput.setText(draft.shipping == null ? "" : draft.shipping);

        attachments.clear();
        if (draft.attachments != null) {
            for (AttachmentDraft file : draft.attachments) {
                if (file == null || file.id == null) {
                    continue;
                }
                AttachmentItem item = new AttachmentItem();
                item.id = file.id;
                item.fileName = file.fileName;
                item.contentType = file.contentType;
                item.remoteUrl = file.remoteUrl;
                item.sizeBytes = file.sizeBytes;
                item.state = STATE_DONE;
                attachments.add(item);
            }
        }
        attachmentAdapter.notifyDataSetChanged();
        updateAttachmentSummary();
        updateProductLabels();
        showStep(draft.step);
        return true;
    }

    private void clearDraft() {
        if (draftPrefs != null) {
            draftPrefs.edit().remove(DRAFT_KEY).apply();
        }
    }

    private boolean isDirty() {
        return initialSnapshot == null || !initialSnapshot.equals(snapshot());
    }

    private String snapshot() {
        StringBuilder builder = new StringBuilder();
        for (ProductRow row : productRows) {
            builder.append(text(row.binding.lineTitle)).append('\u0001')
                    .append(text(row.binding.lineBrand)).append('\u0001')
                    .append(text(row.binding.lineSpec)).append('\u0001')
                    .append(text(row.binding.lineQty)).append('\u0001')
                    .append(text(row.binding.lineUnit)).append('\u0001')
                    .append(text(row.binding.lineDescription)).append('\u0001');
            for (AttachmentItem image : row.images) {
                builder.append(image.id == null ? "" : image.id).append(',');
            }
            builder.append('\u0002');
        }
        builder.append(text(binding.countryInput)).append('\u0001')
                .append(text(binding.cityInput)).append('\u0001')
                .append(text(binding.detailInput)).append('\u0001')
                .append(text(binding.shippingInput)).append('\u0001');
        for (AttachmentItem item : attachments) {
            builder.append(item.id == null ? String.valueOf(item.localUri) : item.id).append('\u0002');
        }
        return builder.toString();
    }

    private boolean validateDelivery() {
        hideFormError();
        binding.countryInput.setError(null);
        binding.cityInput.setError(null);
        binding.detailInput.setError(null);
        binding.shippingInput.setError(null);
        EditText firstError = null;
        if (text(binding.countryInput).isEmpty()) {
            binding.countryInput.setError(getString(R.string.required));
            firstError = binding.countryInput;
        } else if (text(binding.cityInput).isEmpty()) {
            binding.cityInput.setError(getString(R.string.required));
            firstError = binding.cityInput;
        } else if (text(binding.detailInput).isEmpty()) {
            binding.detailInput.setError(getString(R.string.required));
            firstError = binding.detailInput;
        } else if (text(binding.shippingInput).isEmpty()) {
            binding.shippingInput.setError(getString(R.string.required));
            firstError = binding.shippingInput;
        }
        if (firstError != null) {
            showStep(STEP_DELIVERY);
            focusField(firstError);
            showFormError(getString(R.string.error_fix_fields));
            return false;
        }
        return true;
    }

    private boolean validateProducts() {
        hideFormError();
        EditText firstError = null;
        for (ProductRow row : productRows) {
            row.binding.lineTitle.setError(null);
            row.binding.lineBrand.setError(null);
            row.binding.lineSpec.setError(null);
            row.binding.lineQty.setError(null);
            row.binding.lineUnit.setError(null);
            row.binding.lineDescription.setError(null);
        }
        for (ProductRow row : productRows) {
            if (text(row.binding.lineTitle).isEmpty()) {
                row.binding.lineTitle.setError(getString(R.string.error_title_required));
                firstError = row.binding.lineTitle;
                break;
            }
            if (text(row.binding.lineBrand).isEmpty()) {
                row.binding.lineBrand.setError(getString(R.string.required));
                firstError = row.binding.lineBrand;
                break;
            }
            if (text(row.binding.lineSpec).isEmpty()) {
                row.binding.lineSpec.setError(getString(R.string.required));
                firstError = row.binding.lineSpec;
                break;
            }
            String quantityText = text(row.binding.lineQty);
            if (quantityText.isEmpty()) {
                row.binding.lineQty.setError(getString(R.string.error_quantity_required));
                firstError = row.binding.lineQty;
                break;
            }
            try {
                BigDecimal quantity = new BigDecimal(quantityText);
                if (quantity.compareTo(new BigDecimal("0.01")) < 0) {
                    row.binding.lineQty.setError(getString(R.string.error_quantity_positive));
                    firstError = row.binding.lineQty;
                    break;
                }
            } catch (NumberFormatException ex) {
                row.binding.lineQty.setError(getString(R.string.error_quantity_invalid));
                firstError = row.binding.lineQty;
                break;
            }
            if (text(row.binding.lineUnit).isEmpty()) {
                row.binding.lineUnit.setError(getString(R.string.required));
                firstError = row.binding.lineUnit;
                break;
            }
        }
        if (firstError != null) {
            showStep(STEP_PRODUCTS);
            focusField(firstError);
            showFormError(getString(R.string.error_fix_fields));
            return false;
        }
        return true;
    }

    private void focusField(EditText field) {
        field.requestFocus();
        field.post(() -> {
            int[] fieldLocation = new int[2];
            int[] contentLocation = new int[2];
            field.getLocationOnScreen(fieldLocation);
            binding.formContent.getLocationOnScreen(contentLocation);
            int target = Math.max(0, fieldLocation[1] - contentLocation[1] - dp(72));
            binding.formScroll.smoothScrollTo(0, target);
        });
    }

    private void submit() {
        if (hasUploading()) {
            showFormError(getString(R.string.error_attachment_uploading));
            return;
        }
        if (!validateProducts()) {
            return;
        }
        if (!validateDelivery()) {
            return;
        }
        setLoading(true);
        hideFormError();
        String country = text(binding.countryInput);
        String city = text(binding.cityInput);
        String detail = text(binding.detailInput);
        if (editMode) {
            ProductRow row = productRows.get(0);
            BigDecimal quantity = parseQuantity(row);
            Models.DemandUpdate request = new Models.DemandUpdate();
            request.title = text(row.binding.lineTitle);
            request.brand = brandOrDefault(row);
            request.spec = text(row.binding.lineSpec);
            request.description = text(row.binding.lineDescription);
            request.quantity = quantity == null ? BigDecimal.ZERO : quantity;
            request.unit = defaultUnit(row);
            request.destinationCountry = country;
            request.destinationCity = city;
            request.destinationDetail = detail;
            request.shippingMethod = text(binding.shippingInput);
            List<Long> attachmentIds = new ArrayList<>();
            for (AttachmentItem image : row.images) {
                if (image.state == STATE_DONE && image.id != null) {
                    attachmentIds.add(image.id);
                }
            }
            attachmentIds.addAll(currentAttachmentIds());
            request.attachmentIds = attachmentIds;
            request.expectedVersionNo = expectedVersionNo;
            ApiClient.api().updateDemand(demandId, request)
                    .enqueue(new ApiCallback<Models.DemandDetail>(this) {
                        @Override
                        public void onSuccess(Models.DemandDetail data) {
                            setLoading(false);
                            Toast.makeText(DemandCreateActivity.this, R.string.saved, Toast.LENGTH_SHORT).show();
                            finish();
                        }

                        @Override
                        public void onError(String message) {
                            setLoading(false);
                            showFormError(message);
                        }
                    });
        } else {
            submitProducts(0, country, city, detail);
        }
    }

    private void submitProducts(int index, String country, String city, String detail) {
        if (index >= productRows.size()) {
            setLoading(false);
            clearDraft();
            Toast.makeText(this, getString(R.string.demands_created, productRows.size()),
                    Toast.LENGTH_LONG).show();
            finish();
            return;
        }
        ProductRow row = productRows.get(index);
        Models.DemandCreate request = new Models.DemandCreate();
        request.title = text(row.binding.lineTitle);
        request.brand = brandOrDefault(row);
        request.spec = text(row.binding.lineSpec);
        request.description = text(row.binding.lineDescription);
        request.quantity = parseQuantity(row);
        request.unit = defaultUnit(row);
        request.destinationCountry = country;
        request.destinationCity = city;
        request.destinationDetail = detail;
        request.shippingMethod = text(binding.shippingInput);
        List<Long> attachmentIds = new ArrayList<>();
        for (AttachmentItem image : row.images) {
            if (image.state == STATE_DONE && image.id != null) {
                attachmentIds.add(image.id);
            }
        }
        if (index == 0) {
            attachmentIds.addAll(currentAttachmentIds());
        }
        request.attachmentIds = attachmentIds;
        String key = productRows.size() == 1 ? idempotencyKey : idempotencyKey + "-" + index;
        ApiClient.api().createDemand(key, request)
                .enqueue(new ApiCallback<Models.DemandDetail>(this) {
                    @Override
                    public void onSuccess(Models.DemandDetail data) {
                        submitProducts(index + 1, country, city, detail);
                    }

                    @Override
                    public void onError(String message) {
                        setLoading(false);
                        showFormError(getString(R.string.product_n, index + 1) + ": " + message);
                    }
                });
    }

    private BigDecimal parseQuantity(ProductRow row) {
        String value = text(row.binding.lineQty);
        return value.isEmpty() ? null : new BigDecimal(value);
    }

    /** Protocol default sent to the backend; the UI shows the blank field instead. */
    private String brandOrDefault(ProductRow row) {
        String brand = text(row.binding.lineBrand);
        return brand.isEmpty() ? "No Brand" : brand;
    }

    /** Protocol default sent to the backend; the UI shows the blank field instead. */
    private String defaultUnit(ProductRow row) {
        String unit = text(row.binding.lineUnit);
        return unit.isEmpty() ? "pcs" : unit;
    }

    private void setLoading(boolean loading) {
        this.loading = loading;
        binding.submitButton.setEnabled(!loading);
        binding.cancelButton.setEnabled(!loading);
        binding.backButton.setEnabled(!loading);
        binding.addProductButton.setEnabled(!loading);
        updateSubmitLabel();
        updateAttachmentSummary();
    }

    private void updateSubmitLabel() {
        if (loading) {
            binding.submitButton.setText(editMode ? R.string.saving : R.string.submit_in_progress);
        } else if (currentStep < STEP_REVIEW) {
            binding.submitButton.setText(R.string.next_step);
        } else {
            binding.submitButton.setText(editMode ? R.string.save_changes : R.string.submit_demand);
        }
    }

    private void showFormError(String message) {
        if (message == null || message.isBlank()) {
            hideFormError();
            return;
        }
        binding.formError.setText(message);
        binding.formError.setVisibility(View.VISIBLE);
    }

    private void hideFormError() {
        binding.formError.setVisibility(View.GONE);
        binding.formError.setText("");
    }

    // ============================================================
    // attachments
    // ============================================================

    private void openImagePicker() {
        if (loading || hasUploading() || attachments.size() >= MAX_ATTACHMENTS) {
            if (attachments.size() >= MAX_ATTACHMENTS) {
                showFormError(getString(R.string.error_attachment_limit, MAX_ATTACHMENTS));
            }
            return;
        }
        imagePicker.launch(new PickVisualMediaRequest.Builder()
                .setMediaType(ActivityResultContracts.PickVisualMedia.ImageOnly.INSTANCE)
                .build());
    }

    private void onUrisPicked(List<Uri> uris) {
        int remaining = MAX_ATTACHMENTS - attachments.size();
        if (remaining <= 0) {
            showFormError(getString(R.string.error_attachment_limit, MAX_ATTACHMENTS));
            return;
        }
        boolean trimmed = false;
        int accepted = 0;
        for (Uri uri : uris) {
            if (accepted >= remaining) {
                trimmed = true;
                break;
            }
            if (addLocalAttachment(uri)) {
                accepted++;
            }
        }
        if (trimmed) {
            showFormError(getString(R.string.error_attachment_limit, MAX_ATTACHMENTS));
        }
        updateAttachmentSummary();
        uploadPending();
    }

    private boolean addLocalAttachment(Uri uri) {
        String name = fileName(uri);
        String contentType = getContentResolver().getType(uri);
        if (!isSupportedFile(name, contentType)) {
            showFormError(getString(R.string.error_attachment_type));
            return false;
        }
        long size = sizeOf(uri);
        if (size > MAX_FILE_BYTES) {
            showFormError(getString(R.string.error_file_too_large));
            return false;
        }
        AttachmentItem item = new AttachmentItem();
        item.localUri = uri;
        item.fileName = name;
        item.contentType = contentType;
        item.sizeBytes = size;
        item.state = STATE_UPLOADING;
        attachments.add(item);
        attachmentAdapter.notifyItemInserted(attachments.size() - 1);
        return true;
    }

    private boolean isSupportedFile(String name, String contentType) {
        if (contentType != null) {
            if ("image/jpeg".equals(contentType) || "image/png".equals(contentType)
                    || "image/webp".equals(contentType) || "application/pdf".equals(contentType)
                    || "application/vnd.openxmlformats-officedocument.wordprocessingml.document".equals(contentType)
                    || "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet".equals(contentType)
                    || "application/vnd.openxmlformats-officedocument.presentationml.presentation".equals(contentType)) {
                return true;
            }
            if (contentType.startsWith("image/")) {
                return false;
            }
        }
        String lower = name == null ? "" : name.toLowerCase(Locale.ROOT);
        return lower.endsWith(".jpg") || lower.endsWith(".jpeg") || lower.endsWith(".png")
                || lower.endsWith(".webp") || lower.endsWith(".pdf") || lower.endsWith(".docx")
                || lower.endsWith(".xlsx") || lower.endsWith(".pptx");
    }

    private void uploadPending() {
        if (uploadInFlight || loading || isFinishing() || isDestroyed()) {
            return;
        }
        AttachmentItem next = null;
        for (AttachmentItem item : attachments) {
            if (item.state == STATE_UPLOADING) {
                next = item;
                break;
            }
        }
        if (next == null) {
            updateAttachmentSummary();
            return;
        }
        uploadInFlight = true;
        final AttachmentItem item = next;
        try {
            byte[] bytes = readBytes(item.localUri);
            if (bytes.length > MAX_FILE_BYTES) {
                markFailed(item, getString(R.string.error_file_too_large));
                return;
            }
            String contentType = item.contentType;
            if (contentType == null) {
                contentType = getContentResolver().getType(item.localUri);
            }
            if (contentType == null) {
                contentType = "application/octet-stream";
            }
            RequestBody body = RequestBody.create(MediaType.parse(contentType), bytes);
            MultipartBody.Part part = MultipartBody.Part.createFormData("file", item.fileName, body);
            updateAttachmentSummary();
            ApiClient.api().upload(part).enqueue(new ApiCallback<Models.Attachment>(this) {
                @Override
                public void onSuccess(Models.Attachment data) {
                    uploadInFlight = false;
                    if (isFinishing() || isDestroyed()) {
                        return;
                    }
                    if (data != null && data.id != null) {
                        item.id = data.id;
                        item.remoteUrl = data.url;
                        item.contentType = data.contentType;
                        item.sizeBytes = data.sizeBytes;
                        item.state = STATE_DONE;
                        item.errorMessage = null;
                    } else {
                        item.state = STATE_FAILED;
                        item.errorMessage = getString(R.string.error_file_upload);
                        showFormError(item.errorMessage);
                    }
                    refreshAttachment(item);
                    updateAttachmentSummary();
                    uploadPending();
                }

                @Override
                public void onError(String message) {
                    uploadInFlight = false;
                    if (isFinishing() || isDestroyed()) {
                        return;
                    }
                    markFailed(item, message);
                }
            });
        } catch (Exception ex) {
            markFailed(item, getString(R.string.error_file_upload));
        }
    }

    private void markFailed(AttachmentItem item, String message) {
        uploadInFlight = false;
        item.state = STATE_FAILED;
        item.errorMessage = message;
        refreshAttachment(item);
        showFormError(message);
        updateAttachmentSummary();
        uploadPending();
    }

    private void retryUpload(AttachmentItem item) {
        if (loading || item.state != STATE_FAILED) {
            return;
        }
        item.state = STATE_UPLOADING;
        item.errorMessage = null;
        refreshAttachment(item);
        hideFormError();
        updateAttachmentSummary();
        uploadPending();
    }

    private void removeAttachment(AttachmentItem item) {
        if (item.state == STATE_UPLOADING) {
            return;
        }
        int index = attachments.indexOf(item);
        if (index < 0) {
            return;
        }
        attachments.remove(index);
        attachmentAdapter.notifyItemRemoved(index);
        hideFormError();
        updateAttachmentSummary();
    }

    private void refreshAttachment(AttachmentItem item) {
        int index = attachments.indexOf(item);
        if (index >= 0) {
            attachmentAdapter.notifyItemChanged(index);
        }
    }

    private boolean hasUploading() {
        for (ProductRow row : productRows) {
            for (AttachmentItem image : row.images) {
                if (image.state == STATE_UPLOADING) {
                    return true;
                }
            }
        }
        for (AttachmentItem item : attachments) {
            if (item.state == STATE_UPLOADING) {
                return true;
            }
        }
        return false;
    }

    private List<Long> currentAttachmentIds() {
        List<Long> ids = new ArrayList<>();
        for (AttachmentItem item : attachments) {
            if (item.state == STATE_DONE && item.id != null) {
                ids.add(item.id);
            }
        }
        return ids;
    }

    private void updateAttachmentSummary() {
        int count = attachments.size();
        binding.attachmentCount.setText(getString(R.string.attachments_count, count, MAX_ATTACHMENTS));
        binding.attachmentsLimit.setText(getString(R.string.attachments_limit, MAX_ATTACHMENTS));
        boolean canAdd = !loading && !hasUploading() && count < MAX_ATTACHMENTS;
        binding.uploadBox.setEnabled(canAdd);
        binding.addFilesButton.setEnabled(canAdd);
        binding.uploadBox.setAlpha(canAdd ? 1f : 0.55f);
    }

    private long sizeOf(Uri uri) {
        try (Cursor cursor = getContentResolver().query(uri,
                new String[]{OpenableColumns.SIZE}, null, null, null)) {
            if (cursor != null && cursor.moveToFirst()) {
                int column = cursor.getColumnIndex(OpenableColumns.SIZE);
                if (column >= 0 && !cursor.isNull(column)) {
                    return cursor.getLong(column);
                }
            }
        } catch (Exception ignored) {
            // Size is unknown; the upload size is checked again after reading.
        }
        return -1L;
    }

    private String fileName(Uri uri) {
        String name = null;
        try (Cursor cursor = getContentResolver().query(uri,
                new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (cursor != null && cursor.moveToFirst()) {
                int column = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (column >= 0) {
                    name = cursor.getString(column);
                }
            }
        } catch (Exception ignored) {
            // Fall back to a generic file name.
        }
        return name == null || name.isBlank() ? "attachment" : name;
    }

    private byte[] readBytes(Uri uri) throws IOException {
        try (InputStream input = getContentResolver().openInputStream(uri)) {
            if (input == null) {
                throw new IOException("Cannot open " + uri);
            }
            java.io.ByteArrayOutputStream output = new java.io.ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            int read;
            while ((read = input.read(buffer)) != -1) {
                output.write(buffer, 0, read);
            }
            return output.toByteArray();
        }
    }

    private void clearErrorOnEdit(EditText input) {
        input.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                if (input.getError() != null) {
                    input.setError(null);
                }
            }
        });
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private String text(EditText input) {
        return input.getText() == null ? "" : input.getText().toString().trim();
    }

    private static class DemandDraft {
        int step;
        List<ProductDraft> products = new ArrayList<>();
        String country;
        String city;
        String detail;
        String shipping;
        List<AttachmentDraft> attachments = new ArrayList<>();
    }

    private static class ProductDraft {
        String title;
        String brand;
        String spec;
        String quantity;
        String unit;
        String description;
        List<AttachmentDraft> images = new ArrayList<>();
    }

    private static class AttachmentDraft {
        Long id;
        String fileName;
        String contentType;
        String remoteUrl;
        long sizeBytes;
    }

    private static class ProductRow {
        final ItemDemandProductBinding binding;
        final List<AttachmentItem> images = new ArrayList<>();
        AttachmentAdapter imageAdapter;

        ProductRow(ItemDemandProductBinding binding) {
            this.binding = binding;
        }
    }

    private static class AttachmentItem {
        Uri localUri;
        Long id;
        String fileName;
        String contentType;
        long sizeBytes;
        String remoteUrl;
        String errorMessage;
        int state;
    }

    private static class AttachmentAdapter
            extends RecyclerView.Adapter<AttachmentAdapter.ViewHolder> {

        interface Listener {
            void onRemove(AttachmentItem item);

            void onRetry(AttachmentItem item);
        }

        private final List<AttachmentItem> items;
        private final Listener listener;

        AttachmentAdapter(List<AttachmentItem> items, Listener listener) {
            this.items = items;
            this.listener = listener;
        }

        @Override
        public ViewHolder onCreateViewHolder(ViewGroup parent, int viewType) {
            ItemAttachmentThumbBinding binding = ItemAttachmentThumbBinding.inflate(
                    LayoutInflater.from(parent.getContext()), parent, false);
            return new ViewHolder(binding);
        }

        @Override
        public void onBindViewHolder(ViewHolder holder, int position) {
            AttachmentItem item = items.get(position);
            String displayName = item.fileName == null || item.fileName.isBlank()
                    ? "attachment" : item.fileName;
            boolean isImage = item.contentType != null && item.contentType.startsWith("image/");

            holder.fileName.setText(displayName);
            holder.thumbImage.setContentDescription(displayName);

            if (isImage) {
                holder.thumbImage.setVisibility(View.VISIBLE);
                holder.fileBadge.setVisibility(View.GONE);
                if (item.localUri != null) {
                    Glide.with(holder.thumbImage)
                            .load(item.localUri)
                            .placeholder(R.drawable.bg_placeholder)
                            .centerCrop()
                            .into(holder.thumbImage);
                } else {
                    ImageLoader.load(holder.thumbImage, item.remoteUrl);
                }
            } else {
                holder.thumbImage.setVisibility(View.GONE);
                holder.thumbImage.setImageDrawable(null);
                holder.fileBadge.setVisibility(View.VISIBLE);
                holder.fileExt.setText(extensionOf(displayName));
            }

            boolean uploading = item.state == STATE_UPLOADING;
            boolean failed = item.state == STATE_FAILED;
            if (uploading) {
                holder.stateOverlay.setVisibility(View.VISIBLE);
                holder.stateOverlay.setBackgroundResource(R.drawable.bg_upload_scrim);
                holder.stateProgress.setVisibility(View.VISIBLE);
                holder.stateText.setTextColor(ContextCompat.getColor(holder.itemView.getContext(), R.color.ink));
                holder.stateText.setText(R.string.upload_uploading);
                holder.deleteButton.setVisibility(View.GONE);
            } else if (failed) {
                holder.stateOverlay.setVisibility(View.VISIBLE);
                holder.stateOverlay.setBackgroundResource(R.drawable.bg_upload_failed);
                holder.stateProgress.setVisibility(View.GONE);
                holder.stateText.setTextColor(ContextCompat.getColor(holder.itemView.getContext(), R.color.red));
                holder.stateText.setText(R.string.upload_failed);
                holder.deleteButton.setVisibility(View.VISIBLE);
            } else {
                holder.stateOverlay.setVisibility(View.GONE);
                holder.stateProgress.setVisibility(View.GONE);
                holder.deleteButton.setVisibility(View.VISIBLE);
            }

            holder.deleteButton.setContentDescription(holder.itemView.getContext()
                    .getString(R.string.upload_remove) + " " + displayName);
            holder.deleteButton.setOnClickListener(v -> listener.onRemove(item));
            if (item.state == STATE_FAILED) {
                holder.itemView.setClickable(true);
                holder.itemView.setOnClickListener(v -> listener.onRetry(item));
            } else {
                holder.itemView.setClickable(false);
                holder.itemView.setOnClickListener(null);
            }
        }

        @Override
        public int getItemCount() {
            return items.size();
        }

        private String extensionOf(String name) {
            int dot = name.lastIndexOf('.');
            if (dot < 0 || dot == name.length() - 1) {
                return "FILE";
            }
            String ext = name.substring(dot + 1).toUpperCase(Locale.ROOT);
            return ext.length() > 5 ? ext.substring(0, 5) : ext;
        }

        static class ViewHolder extends RecyclerView.ViewHolder {
            final ImageView thumbImage;
            final View fileBadge;
            final TextView fileExt;
            final View stateOverlay;
            final ProgressBar stateProgress;
            final TextView stateText;
            final ImageView deleteButton;
            final TextView fileName;

            ViewHolder(ItemAttachmentThumbBinding binding) {
                super(binding.getRoot());
                thumbImage = binding.thumbImage;
                fileBadge = binding.fileBadge;
                fileExt = binding.fileExt;
                stateOverlay = binding.stateOverlay;
                stateProgress = binding.stateProgress;
                stateText = binding.stateText;
                deleteButton = binding.deleteButton;
                fileName = binding.fileName;
            }
        }
    }
}
