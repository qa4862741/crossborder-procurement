package com.crossborder.procurement.android.ui;

import android.database.Cursor;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.PickVisualMediaRequest;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.crossborder.procurement.android.R;
import com.crossborder.procurement.android.data.ApiCallback;
import com.crossborder.procurement.android.data.ApiClient;
import com.crossborder.procurement.android.databinding.ActivityDemandCreateBinding;
import com.crossborder.procurement.android.databinding.ItemDemandProductBinding;
import com.crossborder.procurement.android.model.Models;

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

public class DemandCreateActivity extends AppCompatActivity {

    private static final int STEP_COUNT = 4;
    private static final int[] STEP_TITLES = {
            R.string.step_general_title, R.string.step_destination_title,
            R.string.step_files_title, R.string.step_review_title
    };
    private static final int[] STEP_SUBTITLES = {
            R.string.step_general_subtitle, R.string.step_destination_subtitle,
            R.string.step_files_subtitle, R.string.step_review_subtitle
    };

    private ActivityDemandCreateBinding binding;
    private final List<ProductRow> productRows = new ArrayList<>();
    private final List<Long> attachmentIds = new ArrayList<>();
    private final String idempotencyKey = UUID.randomUUID().toString();
    private long demandId;
    private boolean editMode;
    private int expectedVersionNo;
    private int uploadedCount;
    private int currentStep;

    private static final String[] FILE_MIME_TYPES = {
            "application/pdf",
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            "application/vnd.openxmlformats-officedocument.presentationml.presentation"
    };

    private final androidx.activity.result.ActivityResultLauncher<PickVisualMediaRequest> picker =
            registerForActivityResult(new ActivityResultContracts.PickMultipleVisualMedia(9), uris -> {
                if (uris != null && !uris.isEmpty()) {
                    uploadAll(uris, 0);
                }
            });

    private final androidx.activity.result.ActivityResultLauncher<String[]> filePicker =
            registerForActivityResult(new ActivityResultContracts.OpenMultipleDocuments(), uris -> {
                if (uris != null && !uris.isEmpty()) {
                    uploadAll(uris, 0);
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityDemandCreateBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        demandId = getIntent().getLongExtra("demandId", 0L);
        editMode = demandId > 0;
        binding.formTitle.setText(editMode ? R.string.edit_demand : R.string.add_demand_title);
        binding.closeButton.setOnClickListener(v -> finish());
        binding.backButton.setOnClickListener(v -> back());
        binding.submitButton.setOnClickListener(v -> next());
        binding.addPhotosButton.setOnClickListener(v -> picker.launch(
                new PickVisualMediaRequest.Builder()
                        .setMediaType(ActivityResultContracts.PickVisualMedia.ImageOnly.INSTANCE)
                        .build()));
        binding.uploadBox.setOnClickListener(v -> picker.launch(
                new PickVisualMediaRequest.Builder()
                        .setMediaType(ActivityResultContracts.PickVisualMedia.ImageOnly.INSTANCE)
                        .build()));
        binding.addFilesButton.setOnClickListener(v -> filePicker.launch(FILE_MIME_TYPES));
        binding.photoCountText.setText(R.string.attachments);
        binding.addProductButton.setVisibility(editMode ? View.GONE : View.VISIBLE);
        binding.addProductButton.setOnClickListener(v -> {
            addProductRow("", "", "", "");
            binding.formScroll.post(() -> binding.formScroll.fullScroll(View.FOCUS_DOWN));
        });
        addProductRow("", "", "", "");
        showStep(0);
        if (editMode) {
            loadDemand();
        } else {
            prefillFromProduct();
        }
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
        binding.productRows.addView(row.getRoot());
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
        for (int i = 0; i < productRows.size(); i++) {
            ProductRow row = productRows.get(i);
            row.binding.lineLabel.setText(getString(R.string.product_n, i + 1));
            row.binding.removeButton.setVisibility(
                    !editMode && productRows.size() > 1 ? View.VISIBLE : View.GONE);
        }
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
                int existing = data.attachments == null ? 0 : data.attachments.size();
                binding.photoCountText.setText(getString(R.string.attachments_selected, existing));
                showStep(0);
            }

            @Override
            public void onError(String message) {
                setLoading(false);
                super.onError(message);
            }
        });
    }

    private void next() {
        if (currentStep == 0 && !validateGeneral()) {
            return;
        }
        if (currentStep < STEP_COUNT - 1) {
            showStep(currentStep + 1);
        } else {
            submit();
        }
    }

    private void back() {
        if (currentStep > 0) {
            showStep(currentStep - 1);
        } else {
            finish();
        }
    }

    private boolean validateGeneral() {
        for (int i = 0; i < productRows.size(); i++) {
            ProductRow row = productRows.get(i);
            if (text(row.binding.lineTitle).isEmpty()) {
                showStep(0);
                row.binding.lineTitle.setError(getString(R.string.error_title_required));
                row.binding.lineTitle.requestFocus();
                return false;
            }
            if (text(row.binding.lineSpec).isEmpty()) {
                showStep(0);
                row.binding.lineSpec.setError(getString(R.string.required));
                row.binding.lineSpec.requestFocus();
                return false;
            }
            if (text(row.binding.lineDescription).isEmpty()) {
                showStep(0);
                row.binding.lineDescription.setError(getString(R.string.required));
                row.binding.lineDescription.requestFocus();
                return false;
            }
            String quantityText = text(row.binding.lineQty);
            if (!quantityText.isEmpty()) {
                try {
                    new BigDecimal(quantityText);
                } catch (NumberFormatException ex) {
                    showStep(0);
                    row.binding.lineQty.setError(getString(R.string.error_quantity_required));
                    row.binding.lineQty.requestFocus();
                    return false;
                }
            }
            row.binding.lineTitle.setError(null);
            row.binding.lineSpec.setError(null);
            row.binding.lineDescription.setError(null);
            row.binding.lineQty.setError(null);
        }
        return true;
    }

    private void showStep(int step) {
        currentStep = Math.max(0, Math.min(STEP_COUNT - 1, step));
        binding.step1.setVisibility(currentStep == 0 ? View.VISIBLE : View.GONE);
        binding.step2.setVisibility(currentStep == 1 ? View.VISIBLE : View.GONE);
        binding.step3.setVisibility(currentStep == 2 ? View.VISIBLE : View.GONE);
        binding.step4.setVisibility(currentStep == 3 ? View.VISIBLE : View.GONE);

        binding.stepTitle.setText(STEP_TITLES[currentStep]);
        binding.stepSubtitle.setText(STEP_SUBTITLES[currentStep]);
        binding.backButton.setText(currentStep == 0 ? R.string.cancel : R.string.back);
        binding.submitButton.setText(currentStep == STEP_COUNT - 1
                ? R.string.submit_demand : R.string.next_step);
        binding.errorText.setText("");

        TextView[] circles = {binding.stepCircle1, binding.stepCircle2,
                binding.stepCircle3, binding.stepCircle4};
        TextView[] labels = {binding.stepLabel1, binding.stepLabel2,
                binding.stepLabel3, binding.stepLabel4};
        View[] connectors = {binding.stepConnector1, binding.stepConnector2,
                binding.stepConnector3};

        for (int i = 0; i < circles.length; i++) {
            if (i < currentStep) {
                circles[i].setText("✓");
                circles[i].setBackgroundResource(R.drawable.bg_step_done);
                circles[i].setTextColor(ContextCompat.getColor(this, R.color.brand));
                labels[i].setTextColor(ContextCompat.getColor(this, R.color.ink));
                labels[i].setTypeface(null, Typeface.NORMAL);
            } else if (i == currentStep) {
                circles[i].setText(String.format(Locale.US, "%02d", i + 1));
                circles[i].setBackgroundResource(R.drawable.bg_step_active);
                circles[i].setTextColor(ContextCompat.getColor(this, R.color.white));
                labels[i].setTextColor(ContextCompat.getColor(this, R.color.ink));
                labels[i].setTypeface(null, Typeface.BOLD);
            } else {
                circles[i].setText(String.format(Locale.US, "%02d", i + 1));
                circles[i].setBackgroundResource(R.drawable.bg_step_inactive);
                circles[i].setTextColor(ContextCompat.getColor(this, R.color.ink_secondary));
                labels[i].setTextColor(ContextCompat.getColor(this, R.color.ink_secondary));
                labels[i].setTypeface(null, Typeface.NORMAL);
            }
        }
        for (int i = 0; i < connectors.length; i++) {
            connectors[i].setBackgroundColor(ContextCompat.getColor(this,
                    i < currentStep ? R.color.brand : R.color.line));
        }

        if (currentStep == STEP_COUNT - 1) {
            populateSummary();
        }
        binding.formScroll.post(() -> binding.formScroll.scrollTo(0, 0));
    }

    private void populateSummary() {
        String country = text(binding.countryInput);
        String city = text(binding.cityInput);
        String detail = text(binding.detailInput);

        binding.summaryTitle.setText(productRows.size() == 1
                ? text(productRows.get(0).binding.lineTitle)
                : getString(R.string.products_section) + " (" + productRows.size() + ")");
        StringBuilder meta = new StringBuilder();
        for (ProductRow row : productRows) {
            String title = text(row.binding.lineTitle);
            String brand = text(row.binding.lineBrand);
            String model = text(row.binding.lineSpec);
            String qty = text(row.binding.lineQty);
            String unit = text(row.binding.lineUnit);
            String description = text(row.binding.lineDescription);
            meta.append(title.isEmpty() ? "-" : title)
                    .append("   ").append(brand.isEmpty() ? getString(R.string.no_brand) : brand)
                    .append("   ").append(model.isEmpty() ? "-" : model)
                    .append("   ").append(qty.isEmpty() ? "-" : qty)
                    .append(" ").append(unit.isEmpty() ? getString(R.string.unit_pcs) : unit);
            if (!description.isEmpty()) {
                meta.append("\n  ").append(description);
            }
            meta.append("\n");
        }
        binding.summaryMeta.setText(meta.toString().trim());

        StringBuilder destination = new StringBuilder();
        appendPart(destination, country);
        appendPart(destination, city);
        appendPart(destination, detail);
        String shipping = text(binding.shippingInput);
        binding.summaryDestination.setText(getString(R.string.summary_destination) + ": "
                + (destination.length() == 0 ? "-" : destination.toString())
                + "   " + shipping);
        String files = getString(R.string.summary_attachments) + ": " + attachmentIds.size();
        if (productRows.size() > 1) {
            files += "   " + getString(R.string.attachments_first_product);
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

    private void uploadAll(List<Uri> uris, int index) {
        if (index >= uris.size()) {
            binding.photoCountText.setText(getString(R.string.attachments_selected, attachmentIds.size()));
            return;
        }
        Uri uri = uris.get(index);
        try {
            byte[] bytes = readBytes(uri);
            String contentType = getContentResolver().getType(uri);
            if (contentType == null) {
                contentType = "application/octet-stream";
            }
            RequestBody body = RequestBody.create(MediaType.parse(contentType), bytes);
            MultipartBody.Part part = MultipartBody.Part.createFormData("file", fileName(uri), body);
            binding.addPhotosButton.setEnabled(false);
            binding.addFilesButton.setEnabled(false);
            ApiClient.api().upload(part).enqueue(new ApiCallback<Models.Attachment>(this) {
                @Override
                public void onSuccess(Models.Attachment data) {
                    binding.addPhotosButton.setEnabled(true);
                    binding.addFilesButton.setEnabled(true);
                    if (data != null && data.id != null) {
                        attachmentIds.add(data.id);
                        uploadedCount++;
                    }
                    uploadAll(uris, index + 1);
                }

                @Override
                public void onError(String message) {
                    binding.addPhotosButton.setEnabled(true);
                    binding.addFilesButton.setEnabled(true);
                    Toast.makeText(DemandCreateActivity.this, message, Toast.LENGTH_LONG).show();
                    uploadAll(uris, index + 1);
                }
            });
        } catch (Exception ex) {
            Toast.makeText(this, R.string.error_file_upload, Toast.LENGTH_SHORT).show();
            uploadAll(uris, index + 1);
        }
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

    private void submit() {
        String country = text(binding.countryInput);
        String city = text(binding.cityInput);
        String detail = text(binding.detailInput);

        if (!validateGeneral()) {
            return;
        }
        setLoading(true);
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
                            binding.errorText.setText(message);
                        }
                    });
        } else {
            submitProducts(0, country, city, detail);
        }
    }

    private void submitProducts(int index, String country, String city, String detail) {
        if (index >= productRows.size()) {
            setLoading(false);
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
        request.attachmentIds = index == 0 ? attachmentIds : new ArrayList<>();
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
                        binding.errorText.setText(getString(R.string.product_n, index + 1)
                                + ": " + message);
                    }
                });
    }

    private BigDecimal parseQuantity(ProductRow row) {
        String text = text(row.binding.lineQty);
        return text.isEmpty() ? null : new BigDecimal(text);
    }

    /** Protocol default sent to the backend; the summary shows a localized label instead. */
    private String brandOrDefault(ProductRow row) {
        String brand = text(row.binding.lineBrand);
        return brand.isEmpty() ? "No Brand" : brand;
    }

    /** Protocol default sent to the backend; the summary shows a localized label instead. */
    private String defaultUnit(ProductRow row) {
        String unit = text(row.binding.lineUnit);
        return unit.isEmpty() ? "pcs" : unit;
    }

    private void setLoading(boolean loading) {
        binding.progress.setVisibility(loading ? View.VISIBLE : View.GONE);
        binding.submitButton.setEnabled(!loading);
        binding.backButton.setEnabled(!loading);
        binding.addPhotosButton.setEnabled(!loading);
        binding.addFilesButton.setEnabled(!loading);
    }

    private String text(EditText input) {
        return input.getText() == null ? "" : input.getText().toString().trim();
    }

    private static class ProductRow {
        final ItemDemandProductBinding binding;

        ProductRow(ItemDemandProductBinding binding) {
            this.binding = binding;
        }
    }
}
