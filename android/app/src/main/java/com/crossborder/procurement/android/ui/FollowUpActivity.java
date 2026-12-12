package com.crossborder.procurement.android.ui;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.crossborder.procurement.android.R;
import com.crossborder.procurement.android.data.ApiCallback;
import com.crossborder.procurement.android.data.ApiClient;
import com.crossborder.procurement.android.databinding.ActivityFollowUpBinding;
import com.crossborder.procurement.android.databinding.ItemEventBinding;
import com.crossborder.procurement.android.databinding.ItemExceptionBinding;
import com.crossborder.procurement.android.model.Models;
import com.crossborder.procurement.android.util.Badge;
import com.crossborder.procurement.android.util.Fmt;
import com.google.android.material.textfield.TextInputEditText;

import java.util.List;

public class FollowUpActivity extends AppCompatActivity {

    private static final String[] EXCEPTION_TYPES = {
            "OUT_OF_STOCK", "SPEC_CHANGE", "PRICE_DISPUTE", "LOGISTICS_DELAY",
            "QUALITY_ISSUE", "CANCELLATION", "OTHER"
    };

    private ActivityFollowUpBinding binding;
    private long followUpId;
    private Models.FollowUpDetail detail;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityFollowUpBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        followUpId = getIntent().getLongExtra("followUpId", 0L);
        binding.toolbar.setNavigationOnClickListener(v -> finish());
        binding.addExceptionButton.setOnClickListener(v -> chooseExceptionType());
        binding.requestCancelButton.setOnClickListener(v -> requestCancellation());
        load();
    }

    private void load() {
        binding.progress.setVisibility(View.VISIBLE);
        ApiClient.api().followUp(followUpId).enqueue(new ApiCallback<Models.FollowUpDetail>(this) {
            @Override
            public void onSuccess(Models.FollowUpDetail data) {
                binding.progress.setVisibility(View.GONE);
                if (data == null) {
                    return;
                }
                detail = data;
                render(data);
            }

            @Override
            public void onError(String message) {
                binding.progress.setVisibility(View.GONE);
                super.onError(message);
            }
        });
    }

    private void render(Models.FollowUpDetail data) {
        Badge.apply(this, binding.statusText, data.stage);
        binding.orderNoText.setText(data.orderNo);
        binding.productText.setText(data.productName);
        binding.quantityText.setText(Fmt.quantity(data.quantity, data.unit));
        binding.totalText.setText(Fmt.money(data.totalAmount, data.currency));
        binding.flagsText.setText(
                getString(R.string.payment_verified) + ": " + yesNo(data.paymentVerified) + "\n"
                        + getString(R.string.goods_locked) + ": " + yesNo(data.goodsLocked) + "\n"
                        + getString(R.string.procurement_released) + ": " + yesNo(data.procurementReleased));
        if (data.qcResult == null) {
            binding.qcText.setText(R.string.pending);
        } else {
            binding.qcText.setText(data.qcResult + (data.qcNote == null ? "" : " · " + data.qcNote)
                    + "\n" + Fmt.date(data.qcCheckedAt, data.customerTimezone));
        }
        if (data.shippedAt == null) {
            binding.shippingText.setText(R.string.pending);
        } else {
            binding.shippingText.setText((data.carrier == null ? "" : data.carrier + " · ")
                    + (data.trackingNo == null ? "" : data.trackingNo) + "\n"
                    + Fmt.date(data.shippedAt, data.customerTimezone));
        }

        binding.eventsContainer.removeAllViews();
        if (data.events == null || data.events.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText(R.string.no_events);
            empty.setTextAppearance(R.style.Text_Caption);
            binding.eventsContainer.addView(empty);
        } else {
            for (Models.FollowUpEvent event : data.events) {
                ItemEventBinding item = ItemEventBinding.inflate(LayoutInflater.from(this),
                        binding.eventsContainer, false);
                item.stageText.setText(event.toStage == null
                        ? event.action : com.crossborder.procurement.android.util.StatusText.of(this, event.toStage));
                item.noteText.setText(event.note == null ? event.action : event.note);
                item.operatorText.setText(event.operatorName);
                item.timeText.setText(Fmt.date(event.createdAt, data.customerTimezone));
                binding.eventsContainer.addView(item.getRoot());
            }
        }

        binding.exceptionsContainer.removeAllViews();
        if (data.exceptions == null || data.exceptions.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText(R.string.no_exceptions);
            empty.setTextAppearance(R.style.Text_Caption);
            binding.exceptionsContainer.addView(empty);
        } else {
            for (Models.ExceptionView exception : data.exceptions) {
                ItemExceptionBinding item = ItemExceptionBinding.inflate(LayoutInflater.from(this),
                        binding.exceptionsContainer, false);
                item.caseText.setText(exception.caseNo + " · " + exception.type);
                Badge.apply(this, item.statusText, exception.status);
                item.descriptionText.setText(exception.description);
                if (exception.proposedSolution != null) {
                    item.solutionText.setVisibility(View.VISIBLE);
                    item.solutionText.setText(getString(R.string.proposed_solution) + ": " + exception.proposedSolution);
                } else {
                    item.solutionText.setVisibility(View.GONE);
                }
                item.getRoot().setOnClickListener(v -> showException(exception));
                binding.exceptionsContainer.addView(item.getRoot());
            }
        }

        boolean terminal = "CLOSED".equals(data.stage) || "CANCELLED".equals(data.stage);
        binding.addExceptionButton.setVisibility(terminal ? View.GONE : View.VISIBLE);
        binding.requestCancelButton.setVisibility(terminal ? View.GONE : View.VISIBLE);
    }

    private String yesNo(boolean value) {
        return value ? getString(R.string.yes) : getString(R.string.no);
    }

    private void chooseExceptionType() {
        String[] labels = new String[EXCEPTION_TYPES.length];
        for (int i = 0; i < EXCEPTION_TYPES.length; i++) {
            labels[i] = com.crossborder.procurement.android.util.ExceptionTypeText.of(this, EXCEPTION_TYPES[i]);
        }
        new AlertDialog.Builder(this)
                .setTitle(R.string.exception_type)
                .setItems(labels, (dialog, which) -> showIssueDialog(EXCEPTION_TYPES[which]))
                .show();
    }

    private void requestCancellation() {
        showIssueDialog("CANCELLATION");
    }

    private void showIssueDialog(String type) {
        View view = getLayoutInflater().inflate(R.layout.dialog_text, null);
        TextInputEditText input = view.findViewById(R.id.textInput);
        input.setHint("CANCELLATION".equals(type) ? R.string.cancel_request_hint : R.string.describe_issue);
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(R.string.add_exception)
                .setView(view)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.submit, null)
                .create();
        dialog.setOnShowListener(ignored -> dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(v -> {
                    String description = input.getText() == null ? "" : input.getText().toString().trim();
                    if (description.isEmpty()) {
                        input.setError(getString(R.string.required));
                        return;
                    }
                    Models.ExceptionCreate request = new Models.ExceptionCreate();
                    request.type = type;
                    request.description = description;
                    request.followUpId = followUpId;
                    ApiClient.api().createException(request).enqueue(new ApiCallback<Models.ExceptionView>(this) {
                        @Override
                        public void onSuccess(Models.ExceptionView data) {
                            dialog.dismiss();
                            Toast.makeText(FollowUpActivity.this, R.string.exception_created,
                                    Toast.LENGTH_SHORT).show();
                            load();
                        }
                    });
                }));
        dialog.show();
    }

    private void showException(Models.ExceptionView exception) {
        StringBuilder message = new StringBuilder(exception.description);
        if (exception.proposedSolution != null) {
            message.append("\n\n").append(getString(R.string.proposed_solution)).append(": ")
                    .append(exception.proposedSolution);
        }
        if (exception.solutionChangedTerms) {
            message.append("\n\n").append(getString(R.string.solution_changed_terms));
        }
        if (exception.resolution != null) {
            message.append("\n\n").append(exception.resolution);
        }
        AlertDialog.Builder builder = new AlertDialog.Builder(this)
                .setTitle(exception.caseNo)
                .setMessage(message.toString())
                .setNegativeButton(R.string.close, null);
        List<String> actions = exception.allowedActions == null ? java.util.Collections.emptyList() : exception.allowedActions;
        if (actions.contains("ACCEPT_SOLUTION")) {
            builder.setPositiveButton(R.string.accept_solution,
                    (dialog, which) -> feedback(exception.id, "ACCEPTED"));
            builder.setNeutralButton(R.string.reject_solution,
                    (dialog, which) -> feedback(exception.id, "REJECTED"));
        }
        builder.show();
    }

    private void feedback(long exceptionId, String decision) {
        Models.FeedbackRequest request = new Models.FeedbackRequest();
        request.decision = decision;
        request.feedback = null;
        ApiClient.api().exceptionFeedback(exceptionId, request)
                .enqueue(new ApiCallback<Models.ExceptionView>(this) {
                    @Override
                    public void onSuccess(Models.ExceptionView data) {
                        Toast.makeText(FollowUpActivity.this, R.string.feedback_sent,
                                Toast.LENGTH_SHORT).show();
                        load();
                    }
                });
    }
}
