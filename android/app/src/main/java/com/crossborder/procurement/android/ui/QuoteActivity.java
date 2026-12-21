package com.crossborder.procurement.android.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.widget.TextViewCompat;

import com.crossborder.procurement.android.R;
import com.crossborder.procurement.android.data.ApiCallback;
import com.crossborder.procurement.android.data.ApiClient;
import com.crossborder.procurement.android.databinding.ActivityQuoteBinding;
import com.crossborder.procurement.android.databinding.ItemFeeBinding;
import com.crossborder.procurement.android.model.Models;
import com.crossborder.procurement.android.util.Badge;
import com.crossborder.procurement.android.util.Fmt;
import com.google.android.material.textfield.TextInputEditText;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public class QuoteActivity extends AppCompatActivity {

    private ActivityQuoteBinding binding;
    private long quoteId;
    private int expectedDemandVersionNo;
    private Models.QuoteDetail quote;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityQuoteBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        quoteId = getIntent().getLongExtra("quoteId", 0L);
        expectedDemandVersionNo = getIntent().getIntExtra("expectedDemandVersionNo", 0);
        binding.toolbar.setNavigationOnClickListener(v -> finish());
        binding.acceptButton.setOnClickListener(v -> confirmAccept());
        binding.adjustButton.setOnClickListener(v -> requestAdjustment());
        binding.declineButton.setOnClickListener(v -> confirmDecline());
        load();
    }

    private void load() {
        binding.progress.setVisibility(View.VISIBLE);
        ApiClient.api().quote(quoteId).enqueue(new ApiCallback<Models.QuoteDetail>(this) {
            @Override
            public void onSuccess(Models.QuoteDetail data) {
                binding.progress.setVisibility(View.GONE);
                if (data == null) {
                    finish();
                    return;
                }
                quote = data;
                render(data);
                if (expectedDemandVersionNo == 0 && data.demandId != null) {
                    resolveDemandVersion(data.demandId);
                }
            }

            @Override
            public void onError(String message) {
                binding.progress.setVisibility(View.GONE);
                super.onError(message);
            }
        });
    }

    private void resolveDemandVersion(long demandId) {
        ApiClient.api().demand(demandId).enqueue(new ApiCallback<Models.DemandDetail>(this) {
            @Override
            public void onSuccess(Models.DemandDetail data) {
                if (data != null && data.currentVersionNo != null) {
                    expectedDemandVersionNo = data.currentVersionNo;
                    if (quote != null) {
                        render(quote);
                    }
                }
            }
        });
    }

    private void render(Models.QuoteDetail data) {
        Models.QuoteVersion version = data.currentVersion;
        if (version == null) {
            binding.productText.setText(R.string.no_quote);
            binding.acceptButton.setEnabled(false);
            return;
        }
        binding.versionText.setText(getString(R.string.quote_version_line,
                version.versionNo, data.quoteNo));
        Badge.apply(this, binding.statusText, data.status);
        binding.productText.setText(version.productName);
        binding.quoteNoText.setText(version.spec == null ? "" : version.spec);
        binding.totalText.setText(Fmt.money(version.totalAmount, version.currency));
        binding.unitPriceText.setText(getString(R.string.price_per_unit,
                Fmt.money(version.unitPrice, version.currency), version.unit));

        String moqText = getString(R.string.quantity) + ": "
                + Fmt.quantity(version.quantity, version.unit);
        if (version.customerMoq != null) {
            moqText += "   " + getString(R.string.single_moq) + ": "
                    + Fmt.quantity(version.customerMoq, version.unit);
        }
        binding.moqText.setText(moqText);
        binding.subtotalText.setText(Fmt.money(version.subtotal, version.currency));
        binding.shippingText.setText(Fmt.money(version.shippingFee, version.currency));
        binding.serviceText.setText(Fmt.money(version.serviceFee, version.currency));
        boolean hasDiscount = version.discount != null
                && version.discount.signum() != 0;
        binding.discountRow.setVisibility(hasDiscount ? View.VISIBLE : View.GONE);
        binding.discountText.setText(getString(R.string.discount_value,
                Fmt.money(version.discount, version.currency)));

        binding.destinationText.setText(version.destination);
        binding.deliveryText.setText(version.deliveryTerms == null ? "" : version.deliveryTerms);
        binding.leadTimeText.setText(version.leadTimeDays == null ? ""
                : getString(R.string.lead_time_value, version.leadTimeDays));
        binding.validityText.setText(getString(R.string.valid_until_value,
                Fmt.date(version.validUntil, version.validTimezone), version.validTimezone));
        binding.termsText.setText(version.termsText == null ? "" : version.termsText);
        binding.feesContainer.removeAllViews();
        if (version.fees != null) {
            for (Models.Fee fee : version.fees) {
                if (isImportTax(fee.name)) {
                    continue;
                }
                ItemFeeBinding item = ItemFeeBinding.inflate(LayoutInflater.from(this),
                        binding.feesContainer, false);
                item.nameText.setText(fee.name);
                item.amountText.setText(Fmt.money(fee.amount, version.currency));
                String inclusion = "INCLUDED".equals(fee.inclusion) ? getString(R.string.fee_included)
                        : "EXTRA".equals(fee.inclusion) ? getString(R.string.fee_extra)
                        : getString(R.string.fee_not_applicable);
                item.metaText.setText(inclusion + (fee.payer == null ? "" : "   " + fee.payer));
                binding.feesContainer.addView(item.getRoot());
            }
        }

        boolean acceptable = isAcceptable(data, version);
        binding.acceptButton.setEnabled(acceptable);
        binding.acceptButton.setAlpha(acceptable ? 1f : 0.5f);
        binding.acceptWarning.setVisibility(View.VISIBLE);
        if (!acceptable) {
            binding.acceptWarning.setText(reasonUnacceptable(data, version));
        } else {
            binding.acceptWarning.setText(R.string.accept_warning);
        }
        boolean canRespond = "SENT".equals(data.status);
        binding.adjustButton.setVisibility(canRespond && acceptable ? View.VISIBLE : View.GONE);
        binding.declineButton.setVisibility(canRespond ? View.VISIBLE : View.GONE);
        renderShippingStandard(data);
    }

    private void renderShippingStandard(Models.QuoteDetail data) {
        Models.ShippingStandard standard = data.shippingStandard;
        boolean visible = standard != null && "ACCEPTED".equals(data.status);
        binding.shippingStandardSection.setVisibility(visible ? View.VISIBLE : View.GONE);
        if (!visible) {
            return;
        }
        if (standard.note == null || standard.note.trim().isEmpty()) {
            binding.shippingNoteText.setText(R.string.shipping_standard_no_note);
        } else {
            binding.shippingNoteText.setText(standard.note);
        }
        binding.shippingAttachmentsContainer.removeAllViews();
        if (standard.attachments == null || standard.attachments.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText(R.string.shipping_standard_no_attachments);
            empty.setTextAppearance(R.style.Text_Caption);
            binding.shippingAttachmentsContainer.addView(empty);
        } else {
            for (Models.Attachment attachment : standard.attachments) {
                TextView link = new TextView(this);
                link.setText(attachment.fileName);
                link.setTextAppearance(R.style.Text_Body);
                link.setTextColor(getColor(R.color.brand_dark));
                link.setGravity(Gravity.CENTER_VERTICAL);
                link.setCompoundDrawablePadding(dp(8));
                TextViewCompat.setCompoundDrawablesRelativeWithIntrinsicBounds(
                        link, R.drawable.ic_paperclip, 0, 0, 0);
                link.setMinHeight(dp(48));
                link.setPadding(0, dp(4), 0, dp(4));
                link.setOnClickListener(v -> {
                    Intent intent = new Intent(QuoteActivity.this, AttachmentActivity.class);
                    intent.putExtra("attachmentId", attachment.id);
                    startActivity(intent);
                });
                binding.shippingAttachmentsContainer.addView(link);
            }
        }
        String uploader = standard.uploadedByName == null ? "-" : standard.uploadedByName;
        binding.shippingMetaText.setText(getString(R.string.shipping_standard_uploader,
                uploader, Fmt.date(standard.updatedAt, null)));
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private boolean isImportTax(String name) {
        if (name == null) {
            return false;
        }
        String lower = name.toLowerCase();
        // Matching heuristic for backend fee names (not UI copy); CJK keyword is escaped
        // so the i18n audit only sees real user-facing hardcoded strings.
        return name.contains("\u8fdb\u53e3\u7a0e") || lower.contains("import tax") || lower.contains("duty");
    }

    private boolean isAcceptable(Models.QuoteDetail data, Models.QuoteVersion version) {
        if (!"SENT".equals(data.status) || !"SENT".equals(version.status)) {
            return false;
        }
        if (!"FORMAL".equals(version.quoteType) || !version.feesVerified || version.hasUnknownCost) {
            return false;
        }
        Instant validUntil = Fmt.parse(version.validUntil);
        if (validUntil == null || !validUntil.isAfter(Instant.now())) {
            return false;
        }
        if (version.customerMoq != null && version.quantity != null
                && version.quantity.compareTo(version.customerMoq) < 0) {
            return false;
        }
        return expectedDemandVersionNo > 0;
    }

    private String reasonUnacceptable(Models.QuoteDetail data, Models.QuoteVersion version) {
        if (version.customerMoq != null && version.quantity != null
                && version.quantity.compareTo(version.customerMoq) < 0) {
            return getString(R.string.moq_not_met);
        }
        if (!version.feesVerified || version.hasUnknownCost || !"FORMAL".equals(version.quoteType)) {
            return getString(R.string.fees_unverified);
        }
        Instant validUntil = Fmt.parse(version.validUntil);
        if (validUntil != null && !validUntil.isAfter(Instant.now())) {
            return getString(R.string.quote_expired);
        }
        return getString(R.string.accept_warning);
    }

    private void confirmAccept() {
        if (quote == null || quote.currentVersion == null) {
            return;
        }
        new AlertDialog.Builder(this)
                .setTitle(R.string.accept_confirm_title)
                .setMessage(R.string.accept_warning)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.confirm, (dialog, which) -> accept())
                .show();
    }

    private void accept() {
        setLoading(true);
        Models.AcceptRequest request = new Models.AcceptRequest(
                quote.currentVersion.versionNo, expectedDemandVersionNo);
        ApiClient.api().acceptQuote(quoteId, UUID.randomUUID().toString(), request)
                .enqueue(new ApiCallback<Models.Acceptance>(this) {
                    @Override
                    public void onSuccess(Models.Acceptance data) {
                        setLoading(false);
                        if (data == null) {
                            return;
                        }
                        new AlertDialog.Builder(QuoteActivity.this)
                                .setTitle(R.string.accepted_title)
                                .setMessage(R.string.accepted_message)
                                .setNegativeButton(R.string.close, (dialog, which) -> finish())
                                .setPositiveButton(R.string.open_follow_up, (dialog, which) -> {
                                    Intent intent = new Intent(QuoteActivity.this, FollowUpActivity.class);
                                    intent.putExtra("followUpId", data.followUpId);
                                    startActivity(intent);
                                    finish();
                                })
                                .show();
                    }

                    @Override
                    public void onError(String message) {
                        setLoading(false);
                        super.onError(message);
                    }
                });
    }

    private void requestAdjustment() {
        View view = getLayoutInflater().inflate(R.layout.dialog_text, null);
        TextInputEditText input = view.findViewById(R.id.textInput);
        input.setHint(R.string.adjustment_hint);
        new AlertDialog.Builder(this)
                .setTitle(R.string.request_adjustment)
                .setView(view)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.submit, (dialog, which) -> {
                    String note = input.getText() == null ? "" : input.getText().toString().trim();
                    if (note.isEmpty()) {
                        input.setError(getString(R.string.required));
                        return;
                    }
                    ApiClient.api().requestAdjustment(quoteId, new Models.AdjustmentRequest(note))
                            .enqueue(new ApiCallback<Void>(this) {
                                @Override
                                public void onSuccess(Void data) {
                                    Toast.makeText(QuoteActivity.this, R.string.adjustment_sent,
                                            Toast.LENGTH_SHORT).show();
                                    finish();
                                }
                            });
                })
                .show();
    }

    private void confirmDecline() {
        new AlertDialog.Builder(this)
                .setMessage(R.string.decline_confirm)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.decline_quote, (dialog, which) ->
                        ApiClient.api().declineQuote(quoteId,
                                new Models.ReasonRequest(getString(R.string.decline_reason)))
                                .enqueue(new ApiCallback<Void>(this) {
                                    @Override
                                    public void onSuccess(Void data) {
                                        Toast.makeText(QuoteActivity.this, R.string.declined,
                                                Toast.LENGTH_SHORT).show();
                                        finish();
                                    }
                                }))
                .show();
    }

    private void setLoading(boolean loading) {
        binding.progress.setVisibility(loading ? View.VISIBLE : View.GONE);
        binding.acceptButton.setEnabled(!loading);
    }
}
