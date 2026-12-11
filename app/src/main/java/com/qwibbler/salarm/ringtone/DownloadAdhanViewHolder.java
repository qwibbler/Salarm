// SPDX-License-Identifier: GPL-3.0-only

package com.qwibbler.salarm.ringtone;

import android.graphics.Typeface;
import android.view.View;

import androidx.recyclerview.widget.RecyclerView;

import com.qwibbler.salarm.databinding.RingtoneItemDownloadAdhanBinding;

public class DownloadAdhanViewHolder extends RecyclerView.ViewHolder {

    private final RingtoneItemDownloadAdhanBinding mBinding;

    public DownloadAdhanViewHolder(View itemView, RingtoneAdapter adapter) {
        super(itemView);

        mBinding = RingtoneItemDownloadAdhanBinding.bind(itemView);
        mBinding.downloadAdhanTitle.setTypeface(adapter.getGeneralTypeface(), Typeface.BOLD);
        mBinding.downloadAdhanSubtitle.setTypeface(adapter.getGeneralTypeface());
    }

    public void bind(RingtoneAdapter.OnRingtoneClickListener listener) {
        itemView.setOnClickListener(v -> {
            if (listener != null) {
                listener.onDownloadAdhanClick();
            }
        });
    }
}
