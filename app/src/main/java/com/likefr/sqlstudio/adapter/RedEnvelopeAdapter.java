package com.likefr.sqlstudio.adapter;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.drawable.Drawable;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import com.likefr.sqlstudio.R;
import com.likefr.sqlstudio.bean.DatabaseConnectionItem;
import com.likefr.sqlstudio.common.DatabaseConnectionManager;
import com.likefr.sqlstudio.inteface.ItemTouchMoveListener;
import com.likefr.sqlstudio.inteface.OnItemClickListener;

import java.util.List;
import java.util.Objects;

/**
 * Description：选择红包适配器
 *
 * @author SGF
 * date:
 */
public class RedEnvelopeAdapter extends RecyclerView.Adapter<RedEnvelopeAdapter.MyViewHolder>
        implements ItemTouchMoveListener, OnItemClickListener {

    private Context context;
    private OnItemClickListener onItemClickListener;
    List<DatabaseConnectionItem> topIconData;


    public RedEnvelopeAdapter(Context context, List<DatabaseConnectionItem> topIconData) {
        this.context = context;
        this.topIconData = topIconData;

    }

    private RecyclerView recyclerView;

    @Override
    public void onAttachedToRecyclerView(@NonNull RecyclerView recyclerView) {
        super.onAttachedToRecyclerView(recyclerView);
        this.recyclerView = recyclerView;
    }

    public RecyclerView getRecyclerView() {
        return recyclerView;
    }


    public void setOnItemClickListener(OnItemClickListener listener) {
        this.onItemClickListener = listener;
    }

    @Override
    public MyViewHolder onCreateViewHolder(ViewGroup parent, int viewType) {
        LayoutInflater inflater = (LayoutInflater) context.getSystemService(context.LAYOUT_INFLATER_SERVICE);
        View view = inflater.inflate(R.layout.listitem2, parent, false);
        return new MyViewHolder(view);
    }

@SuppressLint("ResourceAsColor")
@Override
public void onBindViewHolder(final MyViewHolder holder, int position) {
    DatabaseConnectionItem item = topIconData.get(position);
    String connectionId = item.getConnectionId();

    holder.tvIpPort.setText(item.getIp() + ":" + item.getPort());
    holder.tvUser.setText(item.getUser());
    holder.tvDatabase.setText(item.getDatabase());
    // ✅ 判断是否保持连接
    boolean isConnected = DatabaseConnectionManager.getInstance().containsConnection(connectionId);
    holder.vGreenDot.setVisibility(isConnected ? View.VISIBLE : View.GONE);

    // 设置左侧边框颜色
//    holder.vLeftBorder.setBackgroundColor(R.color.blue_4E5988);
}

    private int getThemeColor(String theme) {
        if (Objects.isNull(theme)) {
            return context.getResources().getColor(R.color.primary);
        }
        switch (theme) {
            case "primary":
                return context.getResources().getColor(R.color.primary);
            case "warning":
                return context.getResources().getColor(R.color.warning);
            case "danger":
                return context.getResources().getColor(R.color.danger);
            case "info":
                return context.getResources().getColor(R.color.info);
            default:
                return context.getResources().getColor(R.color.primary);
        }
    }

    @Override
    public int getItemCount() {
        return topIconData.size();
    }

    @Override
    public boolean onItemMove(int fromPosition, int toPosition) {
        if (fromPosition < topIconData.size() && toPosition < topIconData.size()) {
            // 数据交换
            DatabaseConnectionItem movedItem = topIconData.remove(fromPosition);
            topIconData.add(toPosition, movedItem);

            // 通知 RecyclerView 更新 UI
            notifyItemMoved(fromPosition, toPosition);
            return true;
        }
        return false;
    }


    @Override
    public boolean onItemRemove(int position) {
        return false;
    }


    class MyViewHolder extends RecyclerView.ViewHolder {
        ViewGroup mLlView;
        TextView mTvDelete, mTvEdit, mTvTop;
        // 新增字段
        TextView tvIpPort, tvUser, tvDatabase;
        View vLeftBorder;
        View vGreenDot;
        public MyViewHolder(@NonNull View itemView) {
            super(itemView);
//
            /*侧滑菜单*/
            mLlView = itemView.findViewById(R.id.ll_view);
            mTvDelete = itemView.findViewById(R.id.tv_delete);
            mTvEdit = itemView.findViewById(R.id.tv_edit);
            tvIpPort = itemView.findViewById(R.id.tvIpPort);
            tvUser = itemView.findViewById(R.id.tvUser);
            tvDatabase = itemView.findViewById(R.id.tvDatabase);
//            vLeftBorder = itemView.findViewById(R.id.v_left_border); // 获取左侧边框
            vGreenDot = itemView.findViewById(R.id.v_green_dot);

            // item 点击事件
            mLlView.setOnClickListener(v -> {
                if (onItemClickListener != null) {
                    int pos = getAdapterPosition();
                    if (pos != RecyclerView.NO_POSITION) {
                        onItemClickListener.onItemClick(pos, topIconData.get(pos));
                    }
                }
            });

            // item 长按事件
            mLlView.setOnLongClickListener(v -> {
                if (onItemClickListener != null) {
                    int pos = getAdapterPosition();
                    if (pos != RecyclerView.NO_POSITION) {
                        onItemClickListener.onItemLongClick(pos);
                        return true;
                    }
                }
                return false;
            });

            // 置顶点击
//            mTvTop.setOnClickListener(v -> {
//                int pos = getAdapterPosition();
//                if (pos != RecyclerView.NO_POSITION) {
//                    onItemClickListener.onTopClick(pos);
//                }
//                v.setPressed(true);
//            });

            // 修改点击
            mTvEdit.setOnClickListener(v -> {
                int pos = getAdapterPosition();
                if (pos != RecyclerView.NO_POSITION) {
                    onItemClickListener.onEditClick(pos);
                }
                v.setPressed(true);
            });

            // 删除点击
            mTvDelete.setOnClickListener(v -> {
                int pos = getAdapterPosition();
                if (pos != RecyclerView.NO_POSITION) {
                    onItemClickListener.onDeleteClick(pos);
                }
                v.setPressed(true);
            });
        }
    }



    @Override
    public void onItemClick(int position, DatabaseConnectionItem databaseConnectionItem) {
        // 可选：默认空实现
    }

    @Override
    public void onItemLongClick(int position) {
        // 可选：默认空实现
    }

    @Override
    public void onTopClick(int position) {

    }

    @Override
    public void onEditClick(int position) {

    }

    @Override
    public void onDeleteClick(int position) {

    }


    /**
         * 设置关注按钮背景颜色
         *
         * @param linearLayout 设置的控件
         * @param background   背景颜色
         */
        public void setBackground(LinearLayout linearLayout, int background) {
//                    btn_importWallet.setBackgroundColor(ContextCompat.getColor(getContext(), R.color.light_blue));
            //設置佈局背景色方法一
            Drawable drawable = context.getResources().getDrawable(background);
            linearLayout.setBackgroundDrawable(drawable);
        }
    }