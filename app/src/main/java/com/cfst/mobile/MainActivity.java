package com.cfst.mobile;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.Chip;
import com.google.android.material.materialswitch.MaterialSwitch;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.google.android.material.slider.Slider;
import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.textfield.TextInputEditText;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends AppCompatActivity {
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final List<SpeedResult> rows = new ArrayList<>();
    private CfstEngine engine;
    private ResultAdapter adapter;
    private List<String> bundledCidrs = new ArrayList<>();

    private TextView bestIp, bestMeta, phaseText, emptyHint;
    private LinearProgressIndicator bar;
    private MaterialButton startBtn, stopBtn;
    private Chip chipIps, chipUsable, chipMode;
    private MaterialSwitch httpingSwitch, downloadSwitch;
    private Slider threadSlider, pingSlider, dnSlider, tlSlider, sampleSlider;
    private TextView threadLabel, pingLabel, dnLabel, tlLabel, sampleLabel;
    private TextInputEditText urlInput, coloInput, extraIpInput;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        MaterialToolbar barTop = findViewById(R.id.toolbar);
        setSupportActionBar(barTop);

        bestIp = findViewById(R.id.bestIp);
        bestMeta = findViewById(R.id.bestMeta);
        phaseText = findViewById(R.id.phaseText);
        emptyHint = findViewById(R.id.emptyHint);
        bar = findViewById(R.id.progress);
        startBtn = findViewById(R.id.startBtn);
        stopBtn = findViewById(R.id.stopBtn);
        chipIps = findViewById(R.id.chipIps);
        chipUsable = findViewById(R.id.chipUsable);
        chipMode = findViewById(R.id.chipMode);
        httpingSwitch = findViewById(R.id.httpingSwitch);
        downloadSwitch = findViewById(R.id.downloadSwitch);
        threadSlider = findViewById(R.id.threadSlider);
        pingSlider = findViewById(R.id.pingSlider);
        dnSlider = findViewById(R.id.dnSlider);
        tlSlider = findViewById(R.id.tlSlider);
        sampleSlider = findViewById(R.id.sampleSlider);
        threadLabel = findViewById(R.id.threadLabel);
        pingLabel = findViewById(R.id.pingLabel);
        dnLabel = findViewById(R.id.dnLabel);
        tlLabel = findViewById(R.id.tlLabel);
        sampleLabel = findViewById(R.id.sampleLabel);
        urlInput = findViewById(R.id.urlInput);
        coloInput = findViewById(R.id.coloInput);
        extraIpInput = findViewById(R.id.extraIpInput);

        adapter = new ResultAdapter(rows, this::copyIp);
        RecyclerView list = findViewById(R.id.resultList);
        list.setLayoutManager(new LinearLayoutManager(this));
        list.setAdapter(adapter);

        bindSlider(threadSlider, threadLabel, "并发 %d");
        bindSlider(pingSlider, pingLabel, "测速次数 %d");
        bindSlider(dnSlider, dnLabel, "下载前 %d 个");
        bindSlider(tlSlider, tlLabel, "延迟上限 %d ms");
        sampleLabel.setText(String.format(Locale.US, "抽样 %d 个 IP", (int) sampleSlider.getValue()));
        sampleSlider.addOnChangeListener((sl, v, fromUser) -> {
            sampleLabel.setText(String.format(Locale.US, "抽样 %d 个 IP", (int) v));
            refreshChip();
        });
        httpingSwitch.setOnCheckedChangeListener((b, on) ->
                chipMode.setText(on ? "HTTP" : "TCP"));

        startBtn.setOnClickListener(v -> startRun());
        stopBtn.setOnClickListener(v -> {
            if (engine != null) engine.cancel();
            setRunning(false);
            phaseText.setText("已停止");
        });
        findViewById(R.id.copyBest).setOnClickListener(v -> {
            CharSequence ip = bestIp.getText();
            if (ip != null && ip.length() > 0 && !"等待测速".contentEquals(ip)) copyIp(ip.toString());
        });

        worker.execute(() -> {
            try {
                bundledCidrs = CfstEngine.readCidrs(getResources().openRawResource(R.raw.ip));
                ui.post(this::refreshChip);
            } catch (IOException e) {
                ui.post(() -> phaseText.setText("内置 IP 列表读取失败"));
            }
        });
    }

    private void bindSlider(Slider s, TextView label, String fmt) {
        label.setText(String.format(Locale.US, fmt, (int) s.getValue()));
        s.addOnChangeListener((sl, v, fromUser) ->
                label.setText(String.format(Locale.US, fmt, (int) v)));
    }

    private void refreshChip() {
        int n = sampleSlider == null ? 200 : (int) sampleSlider.getValue();
        chipIps.setText("抽 " + n + " / ~5955");
    }

    private CfstConfig readUi() {
        CfstConfig c = new CfstConfig();
        c.routines = (int) threadSlider.getValue();
        c.pingTimes = (int) pingSlider.getValue();
        c.downloadCount = (int) dnSlider.getValue();
        c.maxDelayMs = (int) tlSlider.getValue();
        c.maxIps = (int) sampleSlider.getValue();
        c.httping = httpingSwitch.isChecked();
        c.disableDownload = !downloadSwitch.isChecked();
        CharSequence url = urlInput.getText();
        if (url != null && url.toString().trim().length() > 0) c.url = url.toString().trim();
        CharSequence colo = coloInput.getText();
        if (colo != null) c.cfcolo = colo.toString().trim();
        CharSequence extra = extraIpInput.getText();
        if (extra != null) c.extraCidrs = extra.toString().trim();
        return c;
    }

    private void startRun() {
        CfstConfig cfg = readUi();
        engine = new CfstEngine(cfg);
        rows.clear();
        adapter.notifyDataSetChanged();
        emptyHint.setVisibility(View.VISIBLE);
        bestIp.setText("测速中…");
        bestMeta.setText("正在从 Cloudflare 官方网段抽样");
        bar.setIndeterminate(true);
        setRunning(true);
        worker.execute(() -> engine.run(bundledCidrs, new CfstEngine.Listener() {
            @Override public void onPhase(String phase, int done, int total, int usable) {
                ui.post(() -> {
                    phaseText.setText(total > 0
                            ? String.format(Locale.US, "%s  %d/%d", phase, done, total)
                            : phase);
                    chipUsable.setText("可用 " + usable);
                    if (total > 0 && !bar.isIndeterminate()) {
                        bar.setMax(total);
                        bar.setProgress(done);
                    } else if (total > 0 && done == 0) {
                        bar.setIndeterminate(false);
                        bar.setMax(total);
                        bar.setProgress(0);
                    } else if (total > 0) {
                        bar.setIndeterminate(false);
                        bar.setMax(total);
                        bar.setProgress(Math.min(done, total));
                    }
                });
            }

            @Override public void onPing(SpeedResult row) { }

            @Override public void onDownload(SpeedResult row) {
                ui.post(() -> upsert(row));
            }

            @Override public void onDone(List<SpeedResult> ranked, SpeedResult best) {
                ui.post(() -> {
                    rows.clear();
                    int n = Math.min(ranked.size(), 30);
                    rows.addAll(ranked.subList(0, n));
                    adapter.notifyDataSetChanged();
                    emptyHint.setVisibility(rows.isEmpty() ? View.VISIBLE : View.GONE);
                    if (best == null) {
                        bestIp.setText("无可用 IP");
                        bestMeta.setText("放宽延迟上限或换测速地址再试");
                    } else {
                        bestIp.setText(best.ip);
                        String meta = String.format(Locale.US,
                                "延迟 %d ms · 丢包 %.0f%% · %.2f MB/s · %s",
                                best.delayMs, best.lossRate() * 100, best.downloadMBps(), best.location());
                        if (best.downloadMBps() <= 0 && engine.lastDownloadError.length() > 0) {
                            String err = engine.lastDownloadError;
                            if (err.length() > 120) err = err.substring(0, 120);
                            meta += "\n下载失败：" + err;
                        }
                        bestMeta.setText(meta);
                    }
                    bar.setIndeterminate(false);
                    bar.setProgress(bar.getMax());
                    phaseText.setText("完成，最优已按下载速度排序");
                    setRunning(false);
                });
            }

            @Override public void onError(String message) {
                ui.post(() -> {
                    phaseText.setText(message);
                    setRunning(false);
                    Snackbar.make(startBtn, message, Snackbar.LENGTH_LONG).show();
                });
            }
        }));
    }

    private void upsert(SpeedResult row) {
        emptyHint.setVisibility(View.GONE);
        int idx = -1;
        for (int i = 0; i < rows.size(); i++) if (rows.get(i).ip.equals(row.ip)) { idx = i; break; }
        if (idx >= 0) {
            rows.set(idx, row);
            adapter.notifyItemChanged(idx);
        } else {
            rows.add(0, row);
            adapter.notifyItemInserted(0);
        }
    }

    private void setRunning(boolean on) {
        startBtn.setEnabled(!on);
        stopBtn.setEnabled(on);
        threadSlider.setEnabled(!on);
        pingSlider.setEnabled(!on);
        dnSlider.setEnabled(!on);
        tlSlider.setEnabled(!on);
        sampleSlider.setEnabled(!on);
        httpingSwitch.setEnabled(!on);
        downloadSwitch.setEnabled(!on);
    }

    private void copyIp(String ip) {
        ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        cm.setPrimaryClip(ClipData.newPlainText("ip", ip));
        Toast.makeText(this, "已复制 " + ip, Toast.LENGTH_SHORT).show();
    }

    @Override
    protected void onDestroy() {
        if (engine != null) engine.cancel();
        worker.shutdownNow();
        super.onDestroy();
    }

    static final class ResultAdapter extends RecyclerView.Adapter<ResultAdapter.VH> {
        interface Click { void on(String ip); }
        private final List<SpeedResult> data;
        private final Click click;
        ResultAdapter(List<SpeedResult> data, Click click) {
            this.data = data;
            this.click = click;
        }

        @NonNull @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_result, parent, false);
            return new VH(v);
        }

        @Override
        public void onBindViewHolder(@NonNull VH h, int pos) {
            SpeedResult r = data.get(pos);
            h.rank.setText(String.valueOf(pos + 1));
            h.ip.setText(r.ip);
            h.meta.setText(String.format(Locale.US, "%d ms · 丢包 %.0f%% · %.2f MB/s · %s",
                    r.delayMs, r.lossRate() * 100, r.downloadMBps(), r.location()));
            h.itemView.setOnClickListener(v -> click.on(r.ip));
        }

        @Override public int getItemCount() { return data.size(); }

        static final class VH extends RecyclerView.ViewHolder {
            final TextView rank, ip, meta;
            VH(View v) {
                super(v);
                rank = v.findViewById(R.id.rank);
                ip = v.findViewById(R.id.ip);
                meta = v.findViewById(R.id.meta);
            }
        }
    }
}
