package com.crossborder.procurement.android.ui;

import android.os.Bundle;
import android.view.View;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.crossborder.procurement.android.R;
import com.crossborder.procurement.android.data.ApiCallback;
import com.crossborder.procurement.android.data.ApiClient;
import com.crossborder.procurement.android.databinding.ActivityGroupDetailBinding;
import com.crossborder.procurement.android.model.Models;
import com.crossborder.procurement.android.util.Badge;
import com.crossborder.procurement.android.util.Fmt;
import com.google.android.material.textfield.TextInputEditText;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

public class GroupDetailActivity extends AppCompatActivity {

    private ActivityGroupDetailBinding binding;
    private long groupId;
    private Models.GroupDetail group;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityGroupDetailBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        groupId = getIntent().getLongExtra("groupId", 0L);
        binding.toolbar.setNavigationOnClickListener(v -> finish());
        binding.joinButton.setOnClickListener(v -> showQuantityDialog(false));
        binding.updateButton.setOnClickListener(v -> showQuantityDialog(true));
        binding.withdrawButton.setOnClickListener(v -> confirmWithdraw());
        load();
    }

    private void load() {
        binding.progress.setVisibility(View.VISIBLE);
        ApiClient.api().groupBuy(groupId).enqueue(new ApiCallback<Models.GroupDetail>(this) {
            @Override
            public void onSuccess(Models.GroupDetail data) {
                binding.progress.setVisibility(View.GONE);
                if (data == null) {
                    return;
                }
                group = data;
                render(data);
            }

            @Override
            public void onError(String message) {
                binding.progress.setVisibility(View.GONE);
                super.onError(message);
            }
        });
    }

    private void render(Models.GroupDetail data) {
        boolean domestic = com.crossborder.procurement.android.util.ScopeText.isDomestic(data.scope);
        Badge.apply(this, binding.statusText, data.status);
        binding.groupNoText.setText(data.groupNo);
        binding.scopeText.setText(domestic
                ? R.string.group_scope_domestic_free_shipping : R.string.group_scope_overseas_group);
        binding.titleText.setText(data.title);
        binding.specText.setText(data.spec == null ? "" : data.spec);
        binding.priceText.setText(getString(R.string.price_per_unit,
                Fmt.money(data.priceAmount, data.currency), data.unit));
        binding.priceTermsText.setText(data.priceTerms == null ? "" : data.priceTerms);
        java.math.BigDecimal displayTotal = data.frozenTotalQty != null
                ? data.frozenTotalQty : data.totalQuantity;
        binding.progressBar.setProgress(Fmt.progress(displayTotal, data.moq));
        binding.totalText.setText(getString(data.frozenTotalQty != null
                        ? R.string.frozen_total : R.string.total_intent) + ": "
                + Fmt.quantity(displayTotal, data.unit) + "   " + getString(R.string.group_moq)
                + " " + Fmt.quantity(data.moq, data.unit) + (data.moqReached
                ? "   " + getString(R.string.status_formed) : ""));
        binding.deadlineText.setText(getString(R.string.deadline) + ": "
                + Fmt.date(data.deadlineAt, data.deadlineTimezone) + "   "
                + remainingLabel(data.deadlineAt));

        binding.myQuantityText.setText(Fmt.quantity(data.myQuantity, data.unit));
        binding.myStatusText.setText(data.myStatus == null
                ? getString(R.string.not_joined) : com.crossborder.procurement.android.util.StatusText.of(this, data.myStatus));

        binding.termsText.setText(buildTerms(data, domestic));

        boolean recruiting = "RECRUITING".equals(data.status);
        Instant deadline = Fmt.parse(data.deadlineAt);
        boolean beforeDeadline = deadline != null && Instant.now().isBefore(deadline);
        boolean active = "ACTIVE".equals(data.myStatus);
        boolean canChange = recruiting && beforeDeadline;
        binding.joinButton.setVisibility(canChange && !active ? View.VISIBLE : View.GONE);
        binding.updateButton.setVisibility(canChange && active ? View.VISIBLE : View.GONE);
        binding.withdrawButton.setVisibility(canChange && active ? View.VISIBLE : View.GONE);

        if ("CLOSED_PENDING_VERIFICATION".equals(data.status)) {
            showNote(R.string.group_closed_note);
        } else if ("FORMED".equals(data.status)) {
            showNote(R.string.group_formed_note);
        } else if ("FAILED".equals(data.status)) {
            showNote(R.string.group_failed_note);
        } else if ("CANCELLED".equals(data.status)) {
            binding.statusNote.setText(data.resultReason == null ? "" : data.resultReason);
            binding.statusNote.setVisibility(View.VISIBLE);
        } else if (data.procurementPaused) {
            binding.statusNote.setText(data.pauseReason == null ? "" : data.pauseReason);
            binding.statusNote.setVisibility(View.VISIBLE);
        } else {
            binding.statusNote.setVisibility(View.GONE);
        }
    }

    private String remainingLabel(String deadlineIso) {
        Instant deadline = Fmt.parse(deadlineIso);
        if (deadline == null) {
            return "";
        }
        Duration duration = Duration.between(Instant.now(), deadline);
        if (duration.isNegative()) {
            return getString(R.string.time_closed);
        }
        long days = duration.toDays();
        long hours = duration.toHours() % 24;
        if (days > 0) {
            return getString(R.string.time_days_hours, days, hours);
        }
        long minutes = duration.toMinutes() % 60;
        return getString(R.string.time_hours_minutes, hours, minutes);
    }

    private void showNote(int stringRes) {
        binding.statusNote.setText(stringRes);
        binding.statusNote.setVisibility(View.VISIBLE);
    }

    private String buildTerms(Models.GroupDetail data, boolean domestic) {
        StringBuilder builder = new StringBuilder();
        builder.append(getString(R.string.group_moq)).append(": ").append(Fmt.quantity(data.moq, data.unit))
                .append("\n").append(getString(R.string.min_participant_qty)).append(": ")
                .append(Fmt.quantity(data.minParticipantQty, data.unit))
                .append("\n").append(getString(R.string.step_qty)).append(": ")
                .append(Fmt.quantity(data.stepQty, data.unit))
                .append("\n").append(getString(R.string.deadline)).append(": ")
                .append(Fmt.date(data.deadlineAt, data.deadlineTimezone)).append(" (")
                .append(data.deadlineTimezone).append(")");
        if (domestic) {
            // Domestic (China) group buys never show an international destination or shipping fee.
            builder.append("\n\n").append(getString(R.string.shipping_fee)).append(": ")
                    .append(getString(R.string.group_free_shipping));
        } else {
            StringBuilder destination = new StringBuilder();
            if (data.destinationCountry != null && !data.destinationCountry.trim().isEmpty()) {
                destination.append(data.destinationCountry.trim());
            }
            if (data.destinationDetail != null && !data.destinationDetail.trim().isEmpty()) {
                if (destination.length() > 0) {
                    destination.append(" / ");
                }
                destination.append(data.destinationDetail.trim());
            }
            if (destination.length() > 0) {
                builder.append("\n\n").append(getString(R.string.destination)).append(": ")
                        .append(destination);
            }
            builder.append("\n\n").append(getString(R.string.shipping_fee)).append(": ")
                    .append(Fmt.money(data.shippingFee == null ? BigDecimal.ZERO : data.shippingFee,
                            data.currency));
        }
        if (data.priceTerms != null) {
            builder.append("\n\n").append(getString(R.string.price_terms)).append(": ").append(data.priceTerms);
        }
        if (data.exitRule != null) {
            builder.append("\n\n").append(getString(R.string.exit_rule)).append(": ").append(data.exitRule);
        }
        if (data.failureRule != null) {
            builder.append("\n\n").append(getString(R.string.failure_rule)).append(": ").append(data.failureRule);
        }
        if (data.serviceTerms != null) {
            builder.append("\n\n").append(getString(R.string.service_terms)).append(": ").append(data.serviceTerms);
        }
        return builder.toString();
    }

    private void showQuantityDialog(boolean update) {
        if (group == null) {
            return;
        }
        View view = getLayoutInflater().inflate(R.layout.dialog_quantity, null);
        TextInputEditText input = view.findViewById(R.id.quantityInput);
        android.widget.TextView hint = view.findViewById(R.id.quantityHint);
        hint.setText(getString(R.string.quantity_hint,
                group.stepQty.stripTrailingZeros().toPlainString(),
                group.unit,
                group.minParticipantQty.stripTrailingZeros().toPlainString()));
        if (update && group.myQuantity != null) {
            input.setText(group.myQuantity.stripTrailingZeros().toPlainString());
        }
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(update ? R.string.update_quantity : R.string.join_group)
                .setView(view)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.confirm, null)
                .create();
        dialog.setOnShowListener(ignored -> dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(v -> {
                    BigDecimal quantity = parseQuantity(input);
                    if (quantity == null) {
                        input.setError(getString(R.string.error_quantity_positive));
                        return;
                    }
                    if (quantity.compareTo(group.minParticipantQty) < 0) {
                        input.setError(getString(R.string.quantity_hint,
                                group.stepQty.stripTrailingZeros().toPlainString(), group.unit,
                                group.minParticipantQty.stripTrailingZeros().toPlainString()));
                        return;
                    }
                    if (quantity.remainder(group.stepQty).compareTo(BigDecimal.ZERO) != 0) {
                        input.setError(getString(R.string.quantity_hint,
                                group.stepQty.stripTrailingZeros().toPlainString(), group.unit,
                                group.minParticipantQty.stripTrailingZeros().toPlainString()));
                        return;
                    }
                    dialog.dismiss();
                    if (update) {
                        updateQuantity(quantity);
                    } else {
                        join(quantity);
                    }
                }));
        dialog.show();
    }

    private BigDecimal parseQuantity(TextInputEditText input) {
        try {
            String value = input.getText() == null ? "" : input.getText().toString().trim();
            BigDecimal quantity = new BigDecimal(value);
            return quantity.compareTo(BigDecimal.ZERO) > 0 ? quantity : null;
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private void join(BigDecimal quantity) {
        binding.progress.setVisibility(View.VISIBLE);
        ApiClient.api().joinGroup(groupId, UUID.randomUUID().toString(),
                        new Models.JoinRequest(quantity, null))
                .enqueue(new ApiCallback<Models.GroupDetail>(this) {
                    @Override
                    public void onSuccess(Models.GroupDetail data) {
                        binding.progress.setVisibility(View.GONE);
                        Toast.makeText(GroupDetailActivity.this, R.string.joined, Toast.LENGTH_SHORT).show();
                        group = data;
                        render(data);
                    }

                    @Override
                    public void onError(String message) {
                        binding.progress.setVisibility(View.GONE);
                        super.onError(message);
                    }
                });
    }

    private void updateQuantity(BigDecimal quantity) {
        if (group.myParticipationId == null) {
            return;
        }
        binding.progress.setVisibility(View.VISIBLE);
        ApiClient.api().updateParticipation(groupId, group.myParticipationId,
                        new Models.ParticipationUpdate(quantity, group.myParticipationVersion))
                .enqueue(new ApiCallback<Models.GroupDetail>(this) {
                    @Override
                    public void onSuccess(Models.GroupDetail data) {
                        binding.progress.setVisibility(View.GONE);
                        Toast.makeText(GroupDetailActivity.this, R.string.updated, Toast.LENGTH_SHORT).show();
                        group = data;
                        render(data);
                    }

                    @Override
                    public void onError(String message) {
                        binding.progress.setVisibility(View.GONE);
                        super.onError(message);
                    }
                });
    }

    private void confirmWithdraw() {
        if (group == null || group.myParticipationId == null) {
            return;
        }
        new AlertDialog.Builder(this)
                .setMessage(R.string.withdraw_confirm)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.withdraw, (dialog, which) -> withdraw())
                .show();
    }

    private void withdraw() {
        binding.progress.setVisibility(View.VISIBLE);
        ApiClient.api().withdrawParticipation(groupId, group.myParticipationId)
                .enqueue(new ApiCallback<Models.GroupDetail>(this) {
                    @Override
                    public void onSuccess(Models.GroupDetail data) {
                        binding.progress.setVisibility(View.GONE);
                        Toast.makeText(GroupDetailActivity.this, R.string.withdrawn, Toast.LENGTH_SHORT).show();
                        group = data;
                        render(data);
                    }

                    @Override
                    public void onError(String message) {
                        binding.progress.setVisibility(View.GONE);
                        super.onError(message);
                    }
                });
    }
}
