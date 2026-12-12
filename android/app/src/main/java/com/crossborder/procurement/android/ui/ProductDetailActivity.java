package com.crossborder.procurement.android.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;

import androidx.appcompat.app.AppCompatActivity;

import com.crossborder.procurement.android.R;
import com.crossborder.procurement.android.data.ApiCallback;
import com.crossborder.procurement.android.data.ApiClient;
import com.crossborder.procurement.android.databinding.ActivityProductDetailBinding;
import com.crossborder.procurement.android.model.Models;
import com.crossborder.procurement.android.util.Fmt;
import com.crossborder.procurement.android.util.ImageLoader;

public class ProductDetailActivity extends AppCompatActivity {

    private ActivityProductDetailBinding binding;
    private long productId;
    private Models.Product product;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityProductDetailBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        productId = getIntent().getLongExtra("productId", 0L);
        binding.toolbar.setNavigationOnClickListener(v -> finish());
        binding.requestQuoteButton.setOnClickListener(v -> requestQuote());
        load();
    }

    private void load() {
        binding.progress.setVisibility(View.VISIBLE);
        ApiClient.api().product(productId).enqueue(new ApiCallback<Models.Product>(this) {
            @Override
            public void onSuccess(Models.Product data) {
                binding.progress.setVisibility(View.GONE);
                if (data == null) {
                    return;
                }
                product = data;
                render(data);
            }

            @Override
            public void onError(String message) {
                binding.progress.setVisibility(View.GONE);
                super.onError(message);
            }
        });
    }

    private void render(Models.Product data) {
        binding.nameText.setText(data.name);
        binding.subtitleText.setText(data.subtitle == null ? "" : data.subtitle);
        binding.categoryText.setText(data.category);
        binding.priceText.setText(Fmt.money(data.priceAmount, data.currency));
        binding.bottomPriceText.setText(Fmt.money(data.priceAmount, data.currency) + " / " + data.unit);
        binding.priceNoteText.setText(data.priceNote == null
                ? getString(R.string.quote_from_product_hint) : data.priceNote);
        binding.moqText.setText(getString(R.string.moq) + ": " + Fmt.quantity(data.moq, data.unit));
        binding.bottomMoqText.setText(getString(R.string.moq_short) + " "
                + Fmt.quantity(data.moq, data.unit));

        StringBuilder meta = new StringBuilder();
        if (data.brand != null) {
            meta.append(getString(R.string.brand)).append(": ").append(data.brand).append("\n");
        }
        if (data.sku != null) {
            meta.append(getString(R.string.sku)).append(": ").append(data.sku).append("\n");
        }
        meta.append(getString(R.string.product_code)).append(": ").append(data.productNo);
        if (data.publishedAt != null) {
            meta.append("\n").append(getString(R.string.published_on)).append(": ")
                    .append(Fmt.date(data.publishedAt, null));
        }
        binding.metaText.setText(meta.toString());
        binding.specText.setText(data.spec == null ? "-" : data.spec);
        binding.descriptionText.setText(data.description == null ? "-" : data.description);
        if (data.imageUrl == null || data.imageUrl.isBlank()) {
            binding.productImage.setVisibility(View.INVISIBLE);
            binding.productImageFallback.setVisibility(View.VISIBLE);
            String name = data.name == null || data.name.isBlank() ? "R" : data.name;
            binding.productImageFallback.setText(name.substring(0, 1).toUpperCase());
        } else {
            binding.productImageFallback.setVisibility(View.GONE);
            binding.productImage.setVisibility(View.VISIBLE);
            ImageLoader.loadFit(binding.productImage, data.imageUrl);
        }
    }

    private void requestQuote() {
        if (product == null) {
            return;
        }
        Intent intent = new Intent(this, DemandCreateActivity.class);
        intent.putExtra("prefillTitle", product.name);
        intent.putExtra("prefillBrand", product.brand);
        intent.putExtra("prefillSpec", product.spec);
        intent.putExtra("prefillUnit", product.unit);
        intent.putExtra("prefillQuantity", product.moq == null ? ""
                : product.moq.stripTrailingZeros().toPlainString());
        intent.putExtra("prefillDescription", product.subtitle == null ? "" : product.subtitle);
        startActivity(intent);
    }
}
