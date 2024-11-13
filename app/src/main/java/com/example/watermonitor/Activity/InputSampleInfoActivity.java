package com.example.watermonitor.Activity;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import android.content.DialogInterface;
import android.content.Intent;
import android.os.Bundle;
import android.os.Parcelable;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.ListView;

import com.example.watermonitor.Item;
import com.example.watermonitor.R;

import java.util.ArrayList;
import java.util.List;

public class InputSampleInfoActivity extends AppCompatActivity {

    private ArrayList<Item> items;
    private ArrayAdapter<String> adapter;
    private ListView itemList;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_input_sample_info);

        items = new ArrayList<>();
        items.add(new Item("水样1", 0, 0, 0)); // 初始的水样信息
        items.add(new Item("水样2", 0, 0, 0));

        itemList = findViewById(R.id.item_list);
        updateItemList();

        // 添加水样信息
        findViewById(R.id.add_item_button).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                addItem();
            }
        });

        // 完成录入，跳转到下一个页面
        findViewById(R.id.complete_button).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent intent = new Intent(InputSampleInfoActivity.this, SampleDetectionActivity.class);
                intent.putParcelableArrayListExtra("item_list", new ArrayList<>(items));
                startActivity(intent);
            }
        });

        // 长按Item进行修改或删除
        itemList.setOnItemLongClickListener(new AdapterView.OnItemLongClickListener() {
            @Override
            public boolean onItemLongClick(AdapterView<?> parent, View view, final int position, long id) {
                final String[] options = {"修改", "删除"};
                new AlertDialog.Builder(InputSampleInfoActivity.this)
                        .setItems(options, new DialogInterface.OnClickListener() {
                            @Override
                            public void onClick(DialogInterface dialog, int which) {
                                switch (which) {
                                    case 0:
                                        renameItem(position);
                                        break;
                                    case 1:
                                        deleteItem(position);
                                        break;
                                }
                            }
                        }).show();
                return true;
            }
        });
    }

    // 更新列表数据
    private void updateItemList() {
        List<String> itemNames = new ArrayList<>();
        for (Item item : items) {
            itemNames.add(item.getName());
        }

        adapter = new ArrayAdapter<>(this, android.R.layout.simple_list_item_1, itemNames);
        itemList.setAdapter(adapter);
    }

    // 添加新水样
    private void addItem() {
        final EditText input = new EditText(this);
        new AlertDialog.Builder(this)
                .setTitle("添加水样")
                .setView(input)
                .setPositiveButton("确定", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        String name = input.getText().toString();
                        if (!name.isEmpty()) {
                            items.add(new Item(name, 0, 0, 0)); // 你可以自定义更多初始值
                            updateItemList();
                        }
                    }
                })
                .setNegativeButton("取消", null)
                .show();
    }

    // 删除水样
    private void deleteItem(int position) {
        items.remove(position);
        updateItemList();
    }

    // 修改水样名称
    private void renameItem(final int position) {
        final EditText input = new EditText(this);
        input.setText(items.get(position).getName());
        new AlertDialog.Builder(this)
                .setTitle("修改水样名称")
                .setView(input)
                .setPositiveButton("确定", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        String newName = input.getText().toString();
                        if (!newName.isEmpty()) {
                            items.get(position).setName(newName);
                            updateItemList();
                        }
                    }
                })
                .setNegativeButton("取消", null)
                .show();
    }
}
