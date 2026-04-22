package com.bosstracker.app.adapter;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.cardview.widget.CardView;
import androidx.recyclerview.widget.RecyclerView;

import com.bosstracker.app.R;
import com.bosstracker.app.model.JobItem;

import java.util.ArrayList;
import java.util.List;

public class JobAdapter extends RecyclerView.Adapter<JobAdapter.ViewHolder> {

    private final Context context;
    private List<JobItem> dataList = new ArrayList<>();

    public JobAdapter(Context context) {
        this.context = context;
    }

    public void setData(List<JobItem> list) {
        this.dataList = list != null ? list : new ArrayList<>();
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(context).inflate(R.layout.item_job, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        JobItem item = dataList.get(position);

        holder.tvCompanyName.setText(item.getCompanyName());
        holder.tvAddress.setText(item.getCompanyAddress());
        holder.tvJobTitle.setText(item.getJobTitle());
        holder.tvPublishTime.setText(item.getPublishTime());

        holder.card.setOnClickListener(v -> {
            if (item.getDetailUrl() != null && !item.getDetailUrl().isEmpty()) {
                Intent intent = new Intent(Intent.ACTION_VIEW,
                        Uri.parse(item.getDetailUrl()));
                context.startActivity(intent);
            }
        });
    }

    @Override
    public int getItemCount() {
        return dataList.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        CardView card;
        TextView tvCompanyName;
        TextView tvAddress;
        TextView tvJobTitle;
        TextView tvPublishTime;

        ViewHolder(View itemView) {
            super(itemView);
            card = (CardView) itemView;
            tvCompanyName = itemView.findViewById(R.id.tv_company_name);
            tvAddress = itemView.findViewById(R.id.tv_address);
            tvJobTitle = itemView.findViewById(R.id.tv_job_title);
            tvPublishTime = itemView.findViewById(R.id.tv_publish_time);
        }
    }
}
