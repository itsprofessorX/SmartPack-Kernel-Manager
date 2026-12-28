package com.smartpack.kernelmanager.fragments.kernel;

import com.smartpack.kernelmanager.R;
import com.smartpack.kernelmanager.fragments.ApplyOnBootFragment;
import com.smartpack.kernelmanager.fragments.DescriptionFragment;
import com.smartpack.kernelmanager.fragments.RecyclerViewFragment;
import com.smartpack.kernelmanager.utils.kernel.devfreq.Devfreq;
import com.smartpack.kernelmanager.views.recyclerview.CardView;
import com.smartpack.kernelmanager.views.recyclerview.DescriptionView;
import com.smartpack.kernelmanager.views.recyclerview.RecyclerViewItem;
import com.smartpack.kernelmanager.views.recyclerview.SelectView;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Displays and tunes non-GPU Linux devfreq buses (DRAM/DVFSRC, DDR/LLCC bandwidth, L3 latency, UFS).
 */
public class DevfreqFragment extends RecyclerViewFragment {

    private List<Devfreq.DeviceNode> mDevices;
    private final Map<String, DescriptionView> mCurViews = new LinkedHashMap<>();
    private final Map<String, String> mCurSnapshots = new LinkedHashMap<>();

    @Override
    protected void init() {
        super.init();
        addViewPagerFragment(ApplyOnBootFragment.newInstance(this));
        addViewPagerFragment(DescriptionFragment.newInstance(
                getString(R.string.devfreq_bus),
                getString(R.string.devfreq_bus_summary)));
    }

    @Override
    protected void addItems(List<RecyclerViewItem> items) {
        mDevices = Devfreq.getDevices();
        mCurViews.clear();
        mCurSnapshots.clear();

        for (Devfreq.DeviceNode node : mDevices) {
            CardView card = new CardView(getActivity());
            card.setTitle(node.displayName);

            DescriptionView curView = new DescriptionView();
            curView.setTitle(getString(R.string.current_frequency));
            long cur = node.getCurFreq();
            curView.setSummary(cur >= 0 ? Devfreq.formatDevfreqValue(cur) : "--");
            card.addItem(curView);
            mCurViews.put(node.id, curView);

            final List<Long> freqs = node.getAvailableFrequencies();
            if (!freqs.isEmpty()) {
                List<String> labels = new ArrayList<>();
                for (long freq : freqs) {
                    labels.add(Devfreq.formatDevfreqValue(freq));
                }

                if (node.hasMaxFreq()) {
                    SelectView maxFreq = new SelectView();
                    maxFreq.setTitle(getString(R.string.max_freq));
                    maxFreq.setItems(labels);
                    maxFreq.setItem(Devfreq.formatDevfreqValue(node.getMaxFreq()));
                    maxFreq.setOnItemSelected((selectView, position, item) ->
                            node.setMaxFreq(freqs.get(position), getActivity()));
                    card.addItem(maxFreq);
                }

                if (node.hasMinFreq()) {
                    SelectView minFreq = new SelectView();
                    minFreq.setTitle(getString(R.string.min_freq));
                    minFreq.setItems(labels);
                    minFreq.setItem(Devfreq.formatDevfreqValue(node.getMinFreq()));
                    minFreq.setOnItemSelected((selectView, position, item) ->
                            node.setMinFreq(freqs.get(position), getActivity()));
                    card.addItem(minFreq);
                }
            }

            if (node.hasGovernor()) {
                SelectView govView = new SelectView();
                govView.setTitle(getString(R.string.governor));
                govView.setItems(node.getAvailableGovernors());
                govView.setItem(node.getGovernor());
                govView.setOnItemSelected((selectView, position, item) ->
                        node.setGovernor(item, getActivity()));
                card.addItem(govView);
            }

            if (card.size() > 0) {
                items.add(card);
            }
        }
    }

    @Override
    protected void refreshThread() {
        super.refreshThread();
        if (mDevices == null) return;
        for (Devfreq.DeviceNode node : mDevices) {
            long cur = node.getCurFreq();
            if (cur >= 0) {
                mCurSnapshots.put(node.id, Devfreq.formatDevfreqValue(cur));
            }
        }
    }

    @Override
    protected void refresh() {
        super.refresh();
        if (!isAdded() || getActivity() == null) return;
        for (Map.Entry<String, String> entry : mCurSnapshots.entrySet()) {
            DescriptionView view = mCurViews.get(entry.getKey());
            if (view != null && entry.getValue() != null) {
                view.setSummary(entry.getValue());
            }
        }
    }
}
