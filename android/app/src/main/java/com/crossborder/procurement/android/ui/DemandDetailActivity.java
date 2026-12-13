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
import com.crossborder.procurement.android.databinding.ActivityDemandDetailBinding;
import com.crossborder.procurement.android.databinding.ItemMessageBinding;
import com.crossborder.procurement.android.databinding.ItemVersionBinding;
import com.crossborder.procurement.android.model.Models;
import com.crossborder.procurement.android.util.Badge;
import com.crossborder.procurement.android.util.Fmt;
import com.google.android.material.textfield.TextInputEditText;

import java.util.List;

public class DemandDetailActivity extends AppCompatActivity {

    private ActivityDemandDetailBinding binding;
    private long demandId;
    private Models.DemandDetail detail;
    private boolean loadedOnce;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityDemandDetailBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        demandId = getIntent().getLongExtra("demandId", 0L);
        binding.toolbar.setNavigationOnClickListener(v -> finish());
        binding.editButton.setOnClickListener(v -> {
            Intent intent = new Intent(this, DemandCreateActivity.class);
            intent.putExtra("demandId", demandId);
            startActivity(intent);
        });
        binding.cancelButton.setOnClickListener(v -> confirmCancel());
        binding.addInfoButton.setOnClickListener(v -> addInformation());
        binding.openQuoteButton.setOnClickListener(v -> openQuote());
        binding.followUpButton.setOnClickListener(v -> {
            if (detail != null && detail.followUpId != null) {
                Intent intent = new Intent(this, FollowUpActivity.class);
                intent.putExtra("followUpId", detail.followUpId);
                startActivity(intent);
            }
        });
        load();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (loadedOnce) {
            load();
        }
    }

    private void load() {
        binding.progress.setVisibility(View.VISIBLE);
        ApiClient.api().demand(demandId).enqueue(new ApiCallback<Models.DemandDetail>(this) {
            @Override
            public void onSuccess(Models.DemandDetail data) {
                binding.progress.setVisibility(View.GONE);
                if (data == null) {
                    return;
                }
                detail = data;
                loadedOnce = true;
                render(data);
            }

            @Override
            public void onError(String message) {
                binding.progress.setVisibility(View.GONE);
                super.onError(message);
            }
        });
    }

    private void render(Models.DemandDetail data) {
        Badge.apply(this, binding.statusText, data.status);
        binding.demandNoText.setText(data.demandNo);
        binding.updatedText.setText(Fmt.date(data.updatedAt, data.customerTimezone));

        Models.DemandVersion version = data.currentVersion;
        if (version != null) {
            binding.productTitle.setText(version.title);
            binding.versionLabel.setText(getString(R.string.version_short, version.versionNo));
            binding.specText.setText(version.spec == null ? "-" : version.spec);
            binding.quantityText.setText(getString(R.string.quantity) + ": "
                    + Fmt.quantity(version.quantity, version.unit));
            binding.destinationText.setText(getString(R.string.destination) + ": "
                    + destination(version));
            binding.descriptionText.setText(version.description == null ? "" : version.description);
        }
        binding.needInfoBanner.setVisibility("NEED_INFO".equals(data.status) ? View.VISIBLE : View.GONE);

        binding.attachmentsContainer.removeAllViews();
        if (data.attachments != null && !data.attachments.isEmpty()) {
            for (Models.Attachment attachment : data.attachments) {
                TextView link = new TextView(this);
                link.setText(attachment.fileName);
                link.setTextColor(getColor(R.color.brand_dark));
                link.setGravity(Gravity.CENTER_VERTICAL);
                link.setTextAppearance(R.style.Text_Caption);
                int pad = Math.round(8 * getResources().getDisplayMetrics().density);
                link.setPadding(0, pad, 0, pad);
                link.setCompoundDrawablePadding(pad);
                TextViewCompat.setCompoundDrawablesRelativeWithIntrinsicBounds(
                        link, R.drawable.ic_paperclip, 0, 0, 0);
                link.setMinHeight(Math.round(48 * getResources().getDisplayMetrics().density));
                link.setOnClickListener(v -> {
                    Intent intent = new Intent(this, AttachmentActivity.class);
                    intent.putExtra("attachmentId", attachment.id);
                    startActivity(intent);
                });
                binding.attachmentsContainer.addView(link);
            }
        } else {
            TextView none = new TextView(this);
            none.setText("-");
            none.setTextAppearance(R.style.Text_Caption);
            binding.attachmentsContainer.addView(none);
        }

        renderQuote(data);
        renderMessages(data);
        renderVersions(data);

        List<String> actions = data.allowedActions == null ? java.util.Collections.emptyList() : data.allowedActions;
        binding.editButton.setVisibility(actions.contains("EDIT") ? View.VISIBLE : View.GONE);
        binding.cancelButton.setVisibility(actions.contains("CANCEL") ? View.VISIBLE : View.GONE);
        binding.addInfoButton.setVisibility(actions.contains("SUPPLEMENT") ? View.VISIBLE : View.GONE);
        binding.followUpButton.setVisibility(data.followUpId != null ? View.VISIBLE : View.GONE);
    }

    private void renderQuote(Models.DemandDetail data) {
        if (data.quote == null || data.quote.currentVersion == null) {
            binding.quoteCard.setVisibility(View.GONE);
            return;
        }
        binding.quoteCard.setVisibility(View.VISIBLE);
        Models.QuoteVersion version = data.quote.currentVersion;
        Badge.apply(this, binding.quoteStatus, data.quote.status);
        binding.quoteTitle.setText(getString(R.string.product_version_line,
                version.productName, version.versionNo));
        binding.quoteTotal.setText(Fmt.money(version.totalAmount, version.currency));
        binding.quoteValidity.setText(getString(R.string.valid_until) + ": "
                + Fmt.date(version.validUntil, version.validTimezone));
        binding.openQuoteButton.setVisibility(View.VISIBLE);
    }

    private void renderMessages(Models.DemandDetail data) {
        binding.messagesContainer.removeAllViews();
        if (data.messages == null || data.messages.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText(R.string.no_messages);
            empty.setTextAppearance(com.crossborder.procurement.android.R.style.Text_Caption);
            binding.messagesContainer.addView(empty);
            return;
        }
        for (Models.Message message : data.messages) {
            ItemMessageBinding item = ItemMessageBinding.inflate(LayoutInflater.from(this),
                    binding.messagesContainer, false);
            String author = message.authorName;
            if ("OPERATOR".equals(message.authorType)) {
                author = getString(R.string.author_with_role, author,
                        getString(R.string.role_operator));
            }
            item.authorText.setText(author);
            item.timeText.setText(Fmt.date(message.createdAt, data.customerTimezone));
            item.contentText.setText(message.content);
            binding.messagesContainer.addView(item.getRoot());
        }
    }

    private void renderVersions(Models.DemandDetail data) {
        binding.versionsContainer.removeAllViews();
        if (data.versions == null) {
            return;
        }
        for (Models.DemandVersion version : data.versions) {
            ItemVersionBinding item = ItemVersionBinding.inflate(LayoutInflater.from(this),
                    binding.versionsContainer, false);
            item.versionText.setText(getString(R.string.version_title_line,
                    version.versionNo, version.title));
            item.detailText.setText(Fmt.quantity(version.quantity, version.unit) + "   "
                    + destination(version));
            item.timeText.setText(Fmt.date(version.createdAt, data.customerTimezone));
            binding.versionsContainer.addView(item.getRoot());
        }
    }

    private String destination(Models.DemandVersion version) {
        StringBuilder builder = new StringBuilder();
        if (version.destinationCountry != null) {
            builder.append(version.destinationCountry);
        }
        if (version.destinationCity != null) {
            builder.append(" / ").append(version.destinationCity);
        }
        if (version.destinationDetail != null) {
            builder.append(" / ").append(version.destinationDetail);
        }
        return builder.length() == 0 ? "-" : builder.toString();
    }

    private void addInformation() {
        showTextDialog(getString(R.string.supplement), getString(R.string.supplement_hint),
                text -> ApiClient.api().supplement(demandId, new Models.MessageRequest(text))
                        .enqueue(new ApiCallback<Models.DemandDetail>(this) {
                            @Override
                            public void onSuccess(Models.DemandDetail data) {
                                Toast.makeText(DemandDetailActivity.this, R.string.saved, Toast.LENGTH_SHORT).show();
                                load();
                            }
                        }));
    }

    private void confirmCancel() {
        showTextDialog(getString(R.string.cancel_demand), getString(R.string.cancel_reason_hint),
                reason -> new AlertDialog.Builder(this)
                        .setMessage(R.string.cancel_demand_confirm)
                        .setNegativeButton(R.string.close, null)
                        .setPositiveButton(R.string.confirm, (dialog, which) ->
                                ApiClient.api().cancelDemand(demandId, new Models.ReasonRequest(reason))
                                        .enqueue(new ApiCallback<Models.DemandDetail>(this) {
                                            @Override
                                            public void onSuccess(Models.DemandDetail data) {
                                                Toast.makeText(DemandDetailActivity.this,
                                                        R.string.status_cancelled, Toast.LENGTH_SHORT).show();
                                                load();
                                            }
                                        }))
                        .show());
    }

    private void openQuote() {
        if (detail == null || detail.quote == null) {
            return;
        }
        Intent intent = new Intent(this, QuoteActivity.class);
        intent.putExtra("quoteId", detail.quote.id);
        intent.putExtra("expectedDemandVersionNo",
                detail.currentVersionNo == null ? 0 : detail.currentVersionNo);
        startActivity(intent);
    }

    private void showTextDialog(String title, String hint, TextCallback callback) {
        View view = getLayoutInflater().inflate(R.layout.dialog_text, null);
        TextInputEditText input = view.findViewById(R.id.textInput);
        input.setHint(hint);
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(title)
                .setView(view)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.submit, null)
                .create();
        dialog.setOnShowListener(ignored -> dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(v -> {
                    String text = input.getText() == null ? "" : input.getText().toString().trim();
                    if (text.isEmpty()) {
                        input.setError(getString(R.string.required));
                        return;
                    }
                    dialog.dismiss();
                    callback.onText(text);
                }));
        dialog.show();
    }

    private interface TextCallback {
        void onText(String text);
    }
}
