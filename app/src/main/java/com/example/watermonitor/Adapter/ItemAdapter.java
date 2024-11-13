package com.example.watermonitor.Adapter;

import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.watermonitor.Item;
import com.example.watermonitor.R;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.BlockingDeque;

public class ItemAdapter extends RecyclerView.Adapter<ItemAdapter.ItemViewHolder> {
    private static final String TAG = "数据选择";
    private List<Item> items = new ArrayList<>();
    private Set<Item> selectedItems = new HashSet<>();
    private OnItemLongClickListener longClickListener;

    public interface OnItemLongClickListener {
        void onItemLongClick(Item item);
    }


    public ItemAdapter(OnItemLongClickListener longClickListener) {
        this.longClickListener = longClickListener;
    }

    @NonNull
    @Override
    public ItemViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View itemView = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_view, parent, false);
        return new ItemViewHolder(itemView);
    }

    @Override
    public void onBindViewHolder(@NonNull ItemViewHolder holder, int position) {
        Item currentItem = items.get(position);
        holder.bind(currentItem, selectedItems.contains(currentItem));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    public void setItems(List<Item> items) {
        this.items = items;
        notifyDataSetChanged();
    }

    public List<Item> getCurrentItems() {
        return items;
    }

    public void setSelectedItems(Set<Item> selectedItems) {
        this.selectedItems = selectedItems;
        notifyDataSetChanged();
    }

    class ItemViewHolder extends RecyclerView.ViewHolder {
        private TextView textViewName;
        private TextView textViewMainValues;
        private TextView textViewReferenceValues;
        private TextView textViewTotalPhosphorusSpec;
        private TextView textViewAmmoniaNitrogenSpec;
        private TextView textViewPotassiumPermanganateSpec;
        private ImageView imageViewCheckMark;

        public ItemViewHolder(@NonNull View itemView) {
            super(itemView);
            textViewName = itemView.findViewById(R.id.text_view_name);
            textViewMainValues = itemView.findViewById(R.id.text_view_main_values);
            textViewReferenceValues = itemView.findViewById(R.id.text_view_reference_values);
            textViewTotalPhosphorusSpec = itemView.findViewById(R.id.text_view_total_phosphorus_spec);
            textViewAmmoniaNitrogenSpec = itemView.findViewById(R.id.text_view_ammonia_nitrogen_spec);
            textViewPotassiumPermanganateSpec = itemView.findViewById(R.id.text_view_potassium_permanganate_spec);
            imageViewCheckMark = itemView.findViewById(R.id.image_view_check_mark);


            itemView.setOnLongClickListener(new View.OnLongClickListener() {
                @Override
                public boolean onLongClick(View v) {
                    longClickListener.onItemLongClick(items.get(getAdapterPosition()));
                    return true;
                }
            });
        }

        public void bind(Item item,boolean isSelected) {
            // 格式化时间
            SimpleDateFormat dateFormat = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault());
            String formattedTime = dateFormat.format(new Date(item.getTime()));

            // 设置文本
            textViewName.setText(String.format("名称: %s     检测时间: %s", item.getName(), formattedTime));
            textViewMainValues.setText(String.format("预测值:\n总磷: %.3f, 氨氮: %.3f, 高锰酸盐: %.3f",
                    item.getTotalPhosphorus(), item.getAmmoniaNitrogen(), item.getPotassiumPermanganate()));
            textViewReferenceValues.setText(String.format("监测值:\n总磷: %.3f, 氨氮: %.3f, 高锰酸盐: %.3f",
                    item.getReferenceTotalPhosphorus(), item.getReferenceAmmoniaNitrogen(), item.getReferencePotassiumPermanganate()));


//            textViewTotalPhosphorusSpec.setText(formatSpecData("总磷光谱", item.getTotalPhosphorus_spec()));
//            textViewAmmoniaNitrogenSpec.setText(formatSpecData("氨氮光谱", item.getAmmoniaNitrogen_spec()));
//            textViewPotassiumPermanganateSpec.setText(formatSpecData("高锰酸盐光谱", item.getPotassiumPermanganate_spec()));

            if (selectedItems.contains(item)) {
                Log.d(TAG, "bind: 我选中了！");
                imageViewCheckMark.setVisibility(View.VISIBLE);
            } else {
                imageViewCheckMark.setVisibility(View.GONE);
            }
        }

        private String formatSpecData(String label, float[] specData) {
            StringBuilder sb = new StringBuilder(label + ": ");
            if (specData.length > 5) {
                for (int i = 0; i < 5; i++) {
                    sb.append(String.format("%.2f", specData[i])).append(", ");
                }
                sb.append("... (length: ").append(specData.length).append(")");
            } else {
                for (float value : specData) {
                    sb.append(String.format("%.2f", value)).append(", ");
                }
            }
            return sb.toString();
        }
    }
}

