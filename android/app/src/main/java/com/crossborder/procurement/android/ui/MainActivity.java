package com.crossborder.procurement.android.ui;

import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;

import com.crossborder.procurement.android.R;
import com.crossborder.procurement.android.databinding.ActivityMainBinding;

public class MainActivity extends AppCompatActivity {

    private ActivityMainBinding binding;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        binding.bottomNav.setOnItemSelectedListener(item -> {
            int id = item.getItemId();
            if (id == R.id.nav_demands) {
                show(new DemandListFragment());
            } else if (id == R.id.nav_products) {
                show(new ProductListFragment());
            } else if (id == R.id.nav_groups) {
                show(new GroupListFragment());
            } else if (id == R.id.nav_quotes) {
                show(new QuotesFragment());
            } else {
                show(new ProfileFragment());
            }
            return true;
        });
        if (savedInstanceState == null) {
            binding.bottomNav.setSelectedItemId(R.id.nav_demands);
        }
    }

    public void selectTab(int itemId) {
        binding.bottomNav.setSelectedItemId(itemId);
    }

    public void openNotifications() {
        show(new NotificationsFragment());
    }

    private void show(Fragment fragment) {
        getSupportFragmentManager().beginTransaction()
                .replace(R.id.fragmentContainer, fragment)
                .commit();
    }
}
