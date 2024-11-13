package com.example.watermonitor.Activity;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.watermonitor.Adapter.ItemSetAdapter;
import com.example.watermonitor.Item;
import com.example.watermonitor.ItemSet;
import com.example.watermonitor.ItemSetViewModel;
import com.example.watermonitor.R;

import java.io.IOException;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class TrainModelActivity extends AppCompatActivity {
    private static final int CREATE_FILE_REQUEST_CODE = 1;
    private static final int PAGE_SIZE = 2; // 每页加载10条记录
    private int currentPage = 0; // 当前页码
    private boolean isLoading = false; // 是否正在加载数据

    private ItemSetViewModel itemSetViewModel;
    private ItemSetAdapter adapter;
    private ItemSet itemSetToExport;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_train_model);

        RecyclerView recyclerView = findViewById(R.id.recycler_view);
        recyclerView.setLayoutManager(new LinearLayoutManager(this));
        recyclerView.setHasFixedSize(true);

        adapter = new ItemSetAdapter(new ItemSetAdapter.OnItemSetClickListener() {
            @Override
            public void onItemSetClick(ItemSet itemSet) {
                adapter.toggleItemSet(itemSet);
            }

            @Override
            public void onItemSetLongClick(ItemSet itemSet) {
                showItemSetOptionsDialog(itemSet);
            }
        });
        recyclerView.setAdapter(adapter);

        itemSetViewModel = new ViewModelProvider(this, ViewModelProvider.AndroidViewModelFactory.getInstance(this.getApplication())).get(ItemSetViewModel.class);
        // 加载第一页数据
        loadMoreData();
//        itemSetViewModel.getAllItemSets().observe(this, new Observer<List<ItemSet>>() {
//            @Override
//            public void onChanged(List<ItemSet> itemSets) {
//                adapter.setItemSets(itemSets);
//            }
//        });
        // 监听 RecyclerView 滚动事件，以实现分页加载
        recyclerView.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override
            public void onScrolled(@NonNull RecyclerView recyclerView, int dx, int dy) {
                super.onScrolled(recyclerView, dx, dy);

                LinearLayoutManager linearLayoutManager = (LinearLayoutManager) recyclerView.getLayoutManager();
                if (!isLoading && linearLayoutManager != null && linearLayoutManager.findLastVisibleItemPosition() >= adapter.getItemCount() - 1) {
                    loadMoreData();
                }
            }
        });
    }


    private void loadMoreData() {
        isLoading = true;
        int offset = currentPage * PAGE_SIZE;

        new Thread(() -> {
            List<ItemSet> newItemSets = itemSetViewModel.getItemSetsWithPagination(PAGE_SIZE, offset);

            runOnUiThread(() -> {
                adapter.addItemSets(newItemSets);
                isLoading = false;
                currentPage++;
            });
        }).start();
    }

    private void showItemSetOptionsDialog(ItemSet itemSet) {
        new AlertDialog.Builder(this)
                .setTitle("选择操作")
                .setItems(new String[]{"导出", "删除"}, (dialog, which) -> {
                    if (which == 0) {
                        showExportConfirmationDialog(itemSet);
                    } else if (which == 1) {
                        deleteItemSet(itemSet);
                    }
                })
                .show();
    }

    private void showExportConfirmationDialog(ItemSet itemSet) {
        new AlertDialog.Builder(this)
                .setTitle("确认导出")
                .setMessage("确定要导出数据集吗？")
                .setPositiveButton("是", (dialog, which) -> {
                    itemSetToExport = itemSet;
                    String formattedTime = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(new Date(itemSet.getTime()));
                    String fileName = itemSet.getName() + "_" + formattedTime + ".csv";
                    createFile(fileName);
                })
                .setNegativeButton("否", null)
                .show();
    }

    private void createFile(String fileName) {
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("text/csv");
        intent.putExtra(Intent.EXTRA_TITLE, fileName);
        startActivityForResult(intent, CREATE_FILE_REQUEST_CODE);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);

        if (requestCode == CREATE_FILE_REQUEST_CODE && resultCode == RESULT_OK) {
            if (data != null) {
                Uri uri = data.getData();
                if (uri != null && itemSetToExport != null) {
                    exportItemSet(itemSetToExport, uri);
                }
            }
        }
    }

    private void exportItemSet(ItemSet itemSet, Uri uri) {
        SimpleDateFormat dateFormat = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault());
        try (OutputStream outputStream = getContentResolver().openOutputStream(uri)) {
            if (outputStream != null) {
                outputStream.write("ID,Name,TP,AN,PP,RefTP,RefAN,RefPP,Time,TP_Spec,AN_Spec,PP_Spec,TP_FIT,AN_FIT,PP_FIT\n".getBytes());

                for (Item item : itemSet.getItems()) {
                    String formattedTime = dateFormat.format(new Date(item.getTime()));
                    System.out.println("Formatted Time: " + formattedTime); // 调试输出检查时间格式
                    outputStream.write((item.getId() + "," +
                            item.getName() + "," +
                            String.format("%.3f", item.getTotalPhosphorus()) + "," +
                            String.format("%.3f", item.getAmmoniaNitrogen()) + "," +
                            String.format("%.3f", item.getPotassiumPermanganate()) + "," +
                            String.format("%.3f", item.getReferenceTotalPhosphorus()) + "," +
                            String.format("%.3f", item.getReferenceAmmoniaNitrogen()) + "," +
                            String.format("%.3f", item.getReferencePotassiumPermanganate()) + "," +
                            formattedTime + "," +
                            formatSpecData(item.getTotalPhosphorus_spec()) + "," +
                            formatSpecData(item.getAmmoniaNitrogen_spec()) + "," +
                            formatSpecData(item.getPotassiumPermanganate_spec()) + "," +
                            formatSpecData(item.getTP_intensity()) + "," +
                            formatSpecData(item.getAN_intensity()) + "," +
                            formatSpecData(item.getPP_intensity()) + "\n").getBytes());
//                            formatSpecData(item.getNewSpec()) + "," +   // 导出新的 float[] 属性
//                            formatImageBufferList(item.getImageBufferList()) + "\n").getBytes());  // 导出 ImageBufferList
                }

                Toast.makeText(this, "数据已导出: " + uri.getPath(), Toast.LENGTH_LONG).show();
            }
        } catch (IOException e) {
            Toast.makeText(this, "导出失败", Toast.LENGTH_SHORT).show();
            e.printStackTrace();
        }
    }

    private String formatSpecData(float[] specData) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < specData.length; i++) {
            sb.append(String.format("%.5f", specData[i]));
            if (i < specData.length - 1) {
                sb.append(" ");
            }
        }
        return sb.toString();
    }

    private String formatImageBufferList(List<float[]> imageBufferList) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < imageBufferList.size(); i++) {
            sb.append(formatSpecData(imageBufferList.get(i)));
            if (i < imageBufferList.size() - 1) {
                sb.append(",");
            }
        }
        return sb.toString();
    }


    private void deleteItemSet(ItemSet itemSet) {
        new AlertDialog.Builder(this)
                .setTitle("确认删除")
                .setMessage("确定要删除数据集吗？")
                .setPositiveButton("是", (dialog, which) -> {
                    itemSetViewModel.deleteItemSet(itemSet);
                    Toast.makeText(TrainModelActivity.this, "数据集已删除", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("否", null)
                .show();
    }
}
