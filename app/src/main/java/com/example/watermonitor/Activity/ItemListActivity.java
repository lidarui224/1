package com.example.watermonitor.Activity;

import android.content.DialogInterface;
import android.os.Bundle;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.Observer;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.watermonitor.Adapter.ItemAdapter;
import com.example.watermonitor.Item;
import com.example.watermonitor.ItemSet;
import com.example.watermonitor.ItemViewModel;
import com.example.watermonitor.R;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class ItemListActivity extends AppCompatActivity {
    private ItemViewModel itemViewModel;
    private ItemAdapter adapter;
    private Spinner spinner;
    private String selectedName;
    private Set<Item> selectedItems = new HashSet<>();
    private Button buttonSelectAll;
    private Button buttonCreateSet;
    private Button buttonDelete;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_item_list);

        RecyclerView recyclerView = findViewById(R.id.recycler_view);
        recyclerView.setLayoutManager(new LinearLayoutManager(this));
        recyclerView.setHasFixedSize(true);

//        adapter = new ItemAdapter();
        adapter = new ItemAdapter(new ItemAdapter.OnItemLongClickListener() {
            @Override
            public void onItemLongClick(Item item) {
                if (selectedItems.contains(item)) {
                    selectedItems.remove(item);
                } else {
                    selectedItems.add(item);
                }
                adapter.notifyDataSetChanged();
                updateActionButtonsVisibility();
            }
        });
        recyclerView.setAdapter(adapter);

        // 初始化 ViewModel
        itemViewModel = new ViewModelProvider(this, ViewModelProvider.AndroidViewModelFactory.getInstance(this.getApplication())).get(ItemViewModel.class);

        spinner = findViewById(R.id.spinner);
        Button buttonSearch = findViewById(R.id.button_search);
        buttonSelectAll = findViewById(R.id.button_select_all);
        buttonCreateSet = findViewById(R.id.button_create_set);
        buttonDelete = findViewById(R.id.button_delete);

        // 观察所有 item 并将其名称加载到 Spinner 中
        itemViewModel.getAllItems().observe(this, new Observer<List<Item>>() {
            @Override
            public void onChanged(List<Item> items) {
                adapter.setItems(items);
                ArrayAdapter<String> spinnerAdapter = new ArrayAdapter<>(ItemListActivity.this, android.R.layout.simple_spinner_item, getItemNames(items));
                spinnerAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
                spinner.setAdapter(spinnerAdapter);
            }
        });

        spinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                selectedName = (String) parent.getItemAtPosition(position);
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
                selectedName = null;
            }
        });

        buttonSearch.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (selectedName != null) {
                    itemViewModel.getItemsByName(selectedName).observe(ItemListActivity.this, new Observer<List<Item>>() {
                        @Override
                        public void onChanged(List<Item> items) {
                            adapter.setItems(items);
                        }
                    });
                } else {
                    itemViewModel.getAllItems().observe(ItemListActivity.this, new Observer<List<Item>>() {
                        @Override
                        public void onChanged(List<Item> items) {
                            adapter.setItems(items);
                        }
                    });
                }
            }
        });

        buttonSelectAll.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                selectedItems.clear();
                selectedItems.addAll(adapter.getCurrentItems());
                adapter.setSelectedItems(selectedItems);
                updateActionButtonsVisibility();
            }
        });

        buttonCreateSet.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (selectedItems.size() > 50) {
                    Toast.makeText(ItemListActivity.this, "最多只能选择50条记录，当前已选择" + selectedItems.size() + "条记录", Toast.LENGTH_SHORT).show();
                } else {
                    createItemSet();
                }
            }
        });

        buttonDelete.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showDeleteConfirmationDialog();
            }
        });

        updateActionButtonsVisibility();
    }


    private void updateActionButtonsVisibility() {
//        Button buttonSelectAll = findViewById(R.id.button_select_all);
//        Button buttonCreateSet = findViewById(R.id.button_create_set);
        if (selectedItems.isEmpty()) {
            buttonSelectAll.setVisibility(View.GONE);
            buttonCreateSet.setVisibility(View.GONE);
            buttonDelete.setVisibility(View.GONE);
        } else {
            buttonSelectAll.setVisibility(View.VISIBLE);
            buttonCreateSet.setVisibility(View.VISIBLE);
            buttonDelete.setVisibility(View.VISIBLE);
        }
    }

    private void createItemSet() {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("创建数据集");

        final EditText input = new EditText(this);
        builder.setView(input);

        builder.setPositiveButton("确定", new DialogInterface.OnClickListener() {
            @Override
            public void onClick(DialogInterface dialog, int which) {
                String setName = input.getText().toString();
                if (!setName.isEmpty() && !selectedItems.isEmpty()) {
                    ItemSet itemSet = new ItemSet(setName, new ArrayList<>(selectedItems));
                    itemViewModel.insertItemSet(itemSet);
                    Toast.makeText(ItemListActivity.this, "数据集已创建", Toast.LENGTH_SHORT).show();
                } else {
                    Toast.makeText(ItemListActivity.this, "名称或项目为空", Toast.LENGTH_SHORT).show();
                }
            }
        });
        builder.setNegativeButton("取消", new DialogInterface.OnClickListener() {
            @Override
            public void onClick(DialogInterface dialog, int which) {
                dialog.cancel();
            }
        });

        builder.show();
    }

    private void showDeleteConfirmationDialog() {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("确认删除");
        builder.setMessage("确定要删除选中的项目吗？");
        builder.setPositiveButton("确定", new DialogInterface.OnClickListener() {
            @Override
            public void onClick(DialogInterface dialog, int which) {
                deleteSelectedItems();
            }
        });
        builder.setNegativeButton("取消", null);
        builder.show();
    }

    private void deleteSelectedItems() {
        for (Item item : selectedItems) {
            itemViewModel.deleteItem(item);
        }
        selectedItems.clear();
        updateActionButtonsVisibility();
        Toast.makeText(this, "选中的项目已删除", Toast.LENGTH_SHORT).show();
    }

    private List<String> getItemNames(List<Item> items) {
        Set<String> namesSet = new HashSet<>();
        for (Item item : items) {
            namesSet.add(item.getName());
        }
        return new ArrayList<>(namesSet);
    }

}
