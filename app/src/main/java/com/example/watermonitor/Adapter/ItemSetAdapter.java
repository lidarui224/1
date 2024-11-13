package com.example.watermonitor.Adapter;


import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.watermonitor.Item;
import com.example.watermonitor.ItemSet;
import com.example.watermonitor.R;

import java.text.SimpleDateFormat;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class ItemSetAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {
    private static final int VIEW_TYPE_ITEM_SET = 0;
    private static final int VIEW_TYPE_ITEM = 1;

    private List<ItemSet> itemSets;
    private Map<ItemSet, Boolean> itemSetExpandedMap = new HashMap<>();
    private OnItemSetClickListener listener;

    public interface OnItemSetClickListener {
        void onItemSetClick(ItemSet itemSet);
        void onItemSetLongClick(ItemSet itemSet);
    }

    public ItemSetAdapter(OnItemSetClickListener listener) {
        this.listener = listener;
    }

    public void setItemSets(List<ItemSet> itemSets) {
        this.itemSets = itemSets;
        notifyDataSetChanged();
    }

    public void addItemSets(List<ItemSet> newItemSets) {
        int startPosition = getItemCount();
        if (itemSets == null) {
            itemSets = newItemSets;
        } else {
            itemSets.addAll(newItemSets);
        }
        notifyItemRangeInserted(startPosition, getItemCount() - startPosition);
    }

    public void toggleItemSet(ItemSet itemSet) {
        if (itemSetExpandedMap.containsKey(itemSet)) {
            itemSetExpandedMap.put(itemSet, !itemSetExpandedMap.get(itemSet));
        } else {
            itemSetExpandedMap.put(itemSet, true);
        }
        notifyDataSetChanged();
    }

    @Override
    public int getItemViewType(int position) {
        if (itemSets == null) {
            throw new IllegalStateException("itemSets is null");
        }

        for (ItemSet itemSet : itemSets) {
            if (position == 0) {
                return VIEW_TYPE_ITEM_SET;
            }
            position--;

            if (itemSetExpandedMap.containsKey(itemSet) && itemSetExpandedMap.get(itemSet)) {
                int itemCount = itemSet.getItems().size();
                if (position < itemCount) {
                    return VIEW_TYPE_ITEM;
                }
                position -= itemCount;
            }
        }
        throw new IllegalStateException("Invalid position");
    }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        if (viewType == VIEW_TYPE_ITEM_SET) {
            View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_set_view, parent, false);
            return new ItemSetViewHolder(view);
        } else {
            View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_view, parent, false);
            return new ItemViewHolder(view);
        }
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        if (itemSets == null) {
            throw new IllegalStateException("itemSets is null");
        }

        for (ItemSet itemSet : itemSets) {
            if (position == 0) {
                ((ItemSetViewHolder) holder).bind(itemSet);
                return;
            }
            position--;

            if (itemSetExpandedMap.containsKey(itemSet) && itemSetExpandedMap.get(itemSet)) {
                int itemCount = itemSet.getItems().size();
                if (position < itemCount) {
                    ((ItemViewHolder) holder).bind(itemSet.getItems().get(position));
                    return;
                }
                position -= itemCount;
            }
        }
    }

    @Override
    public int getItemCount() {
        if (itemSets == null) {
            return 0;
        }

        int count = 0;
        for (ItemSet itemSet : itemSets) {
            count++;
            if (itemSetExpandedMap.containsKey(itemSet) && itemSetExpandedMap.get(itemSet)) {
                count += itemSet.getItems().size();
            }
        }
        return count;
    }

    class ItemSetViewHolder extends RecyclerView.ViewHolder {
        private TextView textViewName;

        public ItemSetViewHolder(@NonNull View itemView) {
            super(itemView);
            textViewName = itemView.findViewById(R.id.text_view_name);

            itemView.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    listener.onItemSetClick(itemSets.get(getAdapterPosition()));
                }
            });

            itemView.setOnLongClickListener(new View.OnLongClickListener() {
                @Override
                public boolean onLongClick(View v) {
                    listener.onItemSetLongClick(itemSets.get(getAdapterPosition()));
                    return true;
                }
            });
        }

        public void bind(ItemSet itemSet) {
            textViewName.setText(itemSet.getName());
        }
    }

    class ItemViewHolder extends RecyclerView.ViewHolder {
        private TextView textViewName;
        private TextView textViewMainValues;
        private TextView textViewReferenceValues;

        public ItemViewHolder(@NonNull View itemView) {
            super(itemView);
            textViewName = itemView.findViewById(R.id.text_view_name);
            textViewMainValues = itemView.findViewById(R.id.text_view_main_values);
            textViewReferenceValues = itemView.findViewById(R.id.text_view_reference_values);
        }

        public void bind(Item item) {
            textViewName.setText(String.format("名称: %s     检测时间: %s", item.getName(), new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(item.getTime())));
            textViewMainValues.setText(String.format("预测值:\n总磷: %.3f, 氨氮: %.3f, 高锰酸盐: %.3f",
                    item.getTotalPhosphorus(), item.getAmmoniaNitrogen(), item.getPotassiumPermanganate()));
            textViewReferenceValues.setText(String.format("监测值:\n总磷: %.3f, 氨氮: %.3f, 高锰酸盐: %.3f",
                    item.getReferenceTotalPhosphorus(), item.getReferenceAmmoniaNitrogen(), item.getReferencePotassiumPermanganate()));
        }
    }
}
