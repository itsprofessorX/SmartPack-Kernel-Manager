package com.smartpack.kernelmanager.views.recyclerview.overallstatistics;

import android.content.res.ColorStateList;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.View;
import android.widget.ProgressBar;

import com.google.android.material.textview.MaterialTextView;
import com.smartpack.kernelmanager.R;
import com.smartpack.kernelmanager.utils.ViewUtils;
import com.smartpack.kernelmanager.views.recyclerview.RecyclerViewItem;

/**
 * Dual-panel hero card item displaying live CPU and GPU frequencies alongside utilization load bars.
 */
public class OverallStatsView extends RecyclerViewItem {

    private View mCpuPanel, mGpuPanel, mDivider;
    private MaterialTextView mCpuFreq, mCpuLoadBadge, mCpuSubLabel;
    private MaterialTextView mGpuFreq, mGpuLoadBadge, mGpuSubLabel;
    private ProgressBar mCpuBar, mGpuBar;

    private CharSequence mCpuFreqText, mCpuSubText;
    private CharSequence mGpuFreqText, mGpuSubText;
    private int mCpuLoad = -1;
    private int mGpuLoad = -1;
    private boolean mShowGpu = true;

    private View.OnClickListener mCpuClickListener;
    private View.OnClickListener mGpuClickListener;

    @Override
    public int getLayoutRes() {
        return R.layout.rv_overall_stats_view;
    }

    @Override
    public void onCreateView(View view) {
        mCpuPanel = view.findViewById(R.id.cpu_stats_panel);
        mGpuPanel = view.findViewById(R.id.gpu_stats_panel);
        mDivider = view.findViewById(R.id.stats_divider);

        mCpuFreq = view.findViewById(R.id.cpu_freq_value);
        mCpuLoadBadge = view.findViewById(R.id.cpu_load_badge);
        mCpuBar = view.findViewById(R.id.cpu_load_bar);
        mCpuSubLabel = view.findViewById(R.id.cpu_sub_label);

        mGpuFreq = view.findViewById(R.id.gpu_freq_value);
        mGpuLoadBadge = view.findViewById(R.id.gpu_load_badge);
        mGpuBar = view.findViewById(R.id.gpu_load_bar);
        mGpuSubLabel = view.findViewById(R.id.gpu_sub_label);

        int accent = ViewUtils.getThemeAccentColor(view.getContext());
        int pillBg = (accent & 0x00FFFFFF) | 0x22000000;
        int padH = Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 7,
                view.getResources().getDisplayMetrics()));
        int padV = Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 2,
                view.getResources().getDisplayMetrics()));
        float radius = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 6,
                view.getResources().getDisplayMetrics());

        styleBadgeAndBar(mCpuLoadBadge, mCpuBar, accent, pillBg, padH, padV, radius);
        styleBadgeAndBar(mGpuLoadBadge, mGpuBar, accent, pillBg, padH, padV, radius);

        super.onCreateView(view);
    }

    private static void styleBadgeAndBar(MaterialTextView badge, ProgressBar bar,
                                         int accent, int pillBg, int padH, int padV, float radius) {
        if (badge != null) {
            GradientDrawable bg = new GradientDrawable();
            bg.setColor(pillBg);
            bg.setCornerRadius(radius);
            badge.setBackground(bg);
            badge.setPadding(padH, padV, padH, padV);
            badge.setTextColor(accent);
        }
        if (bar != null) {
            bar.setProgressTintList(ColorStateList.valueOf(accent));
            bar.setProgressBackgroundTintList(ColorStateList.valueOf(0x28888888));
        }
    }

    public void setShowGpu(boolean showGpu) {
        mShowGpu = showGpu;
        refresh();
    }

    public void setCpuMetrics(CharSequence freqText, int loadPercent, CharSequence subLabel) {
        mCpuFreqText = freqText;
        mCpuLoad = loadPercent;
        mCpuSubText = subLabel;
        refresh();
    }

    public void setGpuMetrics(CharSequence freqText, int loadPercent, CharSequence subLabel) {
        mGpuFreqText = freqText;
        mGpuLoad = loadPercent;
        mGpuSubText = subLabel;
        refresh();
    }

    public void setOnCpuClickListener(View.OnClickListener listener) {
        mCpuClickListener = listener;
        refresh();
    }

    public void setOnGpuClickListener(View.OnClickListener listener) {
        mGpuClickListener = listener;
        refresh();
    }

    @Override
    protected void refresh() {
        super.refresh();

        if (mCpuPanel != null && mCpuClickListener != null) {
            mCpuPanel.setOnClickListener(mCpuClickListener);
        }
        if (mGpuPanel != null && mGpuClickListener != null) {
            mGpuPanel.setOnClickListener(mGpuClickListener);
        }

        if (mGpuPanel != null && mDivider != null) {
            int vis = mShowGpu ? View.VISIBLE : View.GONE;
            mGpuPanel.setVisibility(vis);
            mDivider.setVisibility(vis);
        }

        if (mCpuFreq != null && mCpuFreqText != null) {
            mCpuFreq.setText(mCpuFreqText);
        }
        if (mCpuSubLabel != null && mCpuSubText != null) {
            mCpuSubLabel.setText(mCpuSubText);
        }
        if (mCpuLoadBadge != null && mCpuBar != null) {
            if (mCpuLoad >= 0) {
                int clamped = Math.max(0, Math.min(100, mCpuLoad));
                mCpuLoadBadge.setText(clamped + "%");
                mCpuLoadBadge.setVisibility(View.VISIBLE);
                mCpuBar.setProgress(clamped);
                mCpuBar.setVisibility(View.VISIBLE);
            } else {
                mCpuLoadBadge.setVisibility(View.GONE);
                mCpuBar.setVisibility(View.GONE);
            }
        }

        if (mGpuFreq != null && mGpuFreqText != null) {
            mGpuFreq.setText(mGpuFreqText);
        }
        if (mGpuSubLabel != null && mGpuSubText != null) {
            mGpuSubLabel.setText(mGpuSubText);
        }
        if (mGpuLoadBadge != null && mGpuBar != null) {
            if (mGpuLoad >= 0) {
                int clamped = Math.max(0, Math.min(100, mGpuLoad));
                mGpuLoadBadge.setText(clamped + "%");
                mGpuLoadBadge.setVisibility(View.VISIBLE);
                mGpuBar.setProgress(clamped);
                mGpuBar.setVisibility(View.VISIBLE);
            } else {
                mGpuLoadBadge.setVisibility(View.GONE);
                mGpuBar.setVisibility(View.GONE);
            }
        }
    }
}
