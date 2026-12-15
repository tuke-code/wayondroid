package com.hexadecinull.vineos.importer;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.util.Base64;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Guest-side front end for the host app importer.
 *
 * The host cannot be enumerated from inside the guest. The Wayondroid host
 * publishes its app list and serves install requests through /data/vine-bridge,
 * which the host app starts while the instance is running.
 */
public final class ImportActivity extends Activity {
    private static final File BRIDGE = new File("/data/vine-bridge");
    private static final File APPS_FILE = new File(BRIDGE, "apps.json");
    private static final File REQUEST_FILE = new File(BRIDGE, "request.json");
    private static final File RESULT_FILE = new File(BRIDGE, "result.json");
    private static final long REQUEST_TIMEOUT_MS = 300_000L;

    private final List<HostApp> allApps = new ArrayList<>();
    private final List<HostApp> visibleApps = new ArrayList<>();
    private final Set<String> selected = new LinkedHashSet<>();

    private EditText searchField;
    private ListView listView;
    private TextView statusView;
    private Button importButton;
    private AppAdapter adapter;
    private boolean busy;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(buildContent());
        loadHostApps();
    }

    private View buildContent() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xFFF6F8FC);
        root.setFitsSystemWindows(true);

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.VERTICAL);
        header.setPadding(dp(20), dp(20), dp(20), dp(8));
        TextView title = new TextView(this);
        title.setText("导入应用");
        title.setTextColor(0xFF142033);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 28);
        title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        header.addView(title);
        TextView subtitle = new TextView(this);
        subtitle.setText("把手机上的应用安装到这台虚拟机");
        subtitle.setTextColor(0xFF5F6B7A);
        subtitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        subtitle.setPadding(0, dp(4), 0, 0);
        header.addView(subtitle);
        root.addView(header);

        searchField = new EditText(this);
        searchField.setHint("搜索应用");
        searchField.setSingleLine(true);
        searchField.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        searchField.setPadding(dp(16), dp(10), dp(16), dp(10));
        searchField.setBackgroundColor(Color.TRANSPARENT);
        searchField.setBackgroundResource(android.R.drawable.editbox_background);
        LinearLayout.LayoutParams searchParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        searchParams.setMargins(dp(16), dp(8), dp(16), dp(8));
        root.addView(searchField, searchParams);
        searchField.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                applyFilter();
            }
        });

        adapter = new AppAdapter();
        listView = new ListView(this);
        listView.setAdapter(adapter);
        listView.setDivider(null);
        listView.setDividerHeight(dp(8));
        listView.setPadding(dp(16), 0, dp(16), dp(8));
        listView.setClipToPadding(false);
        listView.setCacheColorHint(Color.TRANSPARENT);
        LinearLayout.LayoutParams listParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        root.addView(listView, listParams);

        statusView = new TextView(this);
        statusView.setText("正在读取宿主应用…");
        statusView.setTextColor(0xFF5F6B7A);
        statusView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        statusView.setPadding(dp(20), dp(4), dp(20), dp(4));
        root.addView(statusView);

        importButton = new Button(this);
        importButton.setAllCaps(false);
        importButton.setText("导入");
        importButton.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        importButton.setOnClickListener(v -> importSelected());
        LinearLayout.LayoutParams buttonParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        buttonParams.setMargins(dp(16), dp(6), dp(16), dp(12));
        root.addView(importButton, buttonParams);
        updateImportButton();
        return root;
    }

    private void loadHostApps() {
        new Thread(() -> {
            long deadline = System.currentTimeMillis() + 20_000L;
            while (!APPS_FILE.isFile() && System.currentTimeMillis() < deadline) {
                sleep(500);
            }
            if (!APPS_FILE.isFile()) {
                runOnUiThread(() -> {
                    statusView.setText("无法连接宿主。请先启动 Wayondroid 虚拟机，然后重新打开本应用。");
                    updateImportButton();
                });
                return;
            }
            final List<HostApp> loaded = new ArrayList<>();
            try {
                JSONObject root = new JSONObject(readText(APPS_FILE));
                JSONArray apps = root.optJSONArray("apps");
                if (apps != null) {
                    for (int i = 0; i < apps.length(); i++) {
                        JSONObject item = apps.optJSONObject(i);
                        if (item == null) continue;
                        String pkg = item.optString("package");
                        if (pkg.isEmpty()) continue;
                        HostApp app = new HostApp();
                        app.packageName = pkg;
                        app.label = item.optString("label", pkg);
                        app.targetSdk = item.optInt("api", 0);
                        String encoded = item.optString("icon");
                        if (!encoded.isEmpty()) {
                            try {
                                byte[] bytes = Base64.decode(encoded, Base64.DEFAULT);
                                if (bytes.length > 0) {
                                    app.icon = BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
                                }
                            } catch (Exception ignored) {
                                // A missing icon does not block importing.
                            }
                        }
                        loaded.add(app);
                    }
                }
            } catch (Exception e) {
                runOnUiThread(() -> statusView.setText("无法读取宿主列表：" + e.getMessage()));
                return;
            }
            Collections.sort(loaded, (a, b) -> a.label.toLowerCase().compareTo(b.label.toLowerCase()));
            runOnUiThread(() -> {
                allApps.clear();
                allApps.addAll(loaded);
                applyFilter();
                statusView.setText("共 " + allApps.size() + " 个手机应用");
                updateImportButton();
            });
        }, "host-app-list").start();
    }

    private void applyFilter() {
        if (adapter == null) return;
        String query = searchField == null ? "" : searchField.getText().toString().trim().toLowerCase();
        visibleApps.clear();
        if (query.isEmpty()) {
            visibleApps.addAll(allApps);
        } else {
            for (HostApp app : allApps) {
                if (app.label.toLowerCase().contains(query)
                        || app.packageName.toLowerCase().contains(query)) {
                    visibleApps.add(app);
                }
            }
        }
        adapter.notifyDataSetChanged();
    }

    private void updateImportButton() {
        if (importButton == null) return;
        importButton.setEnabled(!busy && !selected.isEmpty());
        importButton.setText(selected.isEmpty() ? "导入" : "导入 " + selected.size() + " 个");
        if (listView != null) listView.setEnabled(!busy);
        if (searchField != null) searchField.setEnabled(!busy);
    }

    private String labelFor(String packageName) {
        for (HostApp app : allApps) {
            if (app.packageName.equals(packageName)) return app.label;
        }
        return packageName;
    }

    private void importSelected() {
        if (busy || selected.isEmpty()) return;
        final List<String> packages = new ArrayList<>(selected);
        busy = true;
        updateImportButton();
        adapter.notifyDataSetChanged();
        new Thread(() -> {
            int succeeded = 0;
            final List<String> imported = new ArrayList<>();
            final List<String> failures = new ArrayList<>();
            for (int i = 0; i < packages.size(); i++) {
                final String pkg = packages.get(i);
                final String label = labelFor(pkg);
                final int index = i + 1;
                final int total = packages.size();
                runOnUiThread(() -> statusView.setText("正在导入 " + label + "（" + index + "/" + total + "）…"));
                RequestResult result = requestImport(pkg);
                if (result.ok) {
                    succeeded++;
                    imported.add(pkg);
                } else {
                    String message = result.message == null || result.message.isEmpty() ? "导入失败" : result.message;
                    failures.add(label + "：" + message);
                }
            }
            final int okCount = succeeded;
            runOnUiThread(() -> {
                busy = false;
                selected.removeAll(imported);
                applyFilter();
                updateImportButton();
                adapter.notifyDataSetChanged();
                if (failures.isEmpty()) {
                    statusView.setText("导入完成（" + okCount + " 个应用）");
                    Toast.makeText(ImportActivity.this, "导入完成", Toast.LENGTH_SHORT).show();
                } else {
                    statusView.setText("导入完成 " + okCount + " 个，失败 " + failures.size() + " 个");
                    new AlertDialog.Builder(ImportActivity.this)
                            .setTitle("导入结果")
                            .setMessage(TextUtils.join("\n\n", failures))
                            .setPositiveButton("知道了", null)
                            .show();
                }
            });
        }, "host-app-import").start();
    }

    private RequestResult requestImport(String packageName) {
        String id = UUID.randomUUID().toString();
        try {
            JSONObject request = new JSONObject();
            request.put("id", id);
            request.put("package", packageName);
            File temp = new File(BRIDGE, "request.json.tmp");
            writePublic(temp, request.toString());
            if (!temp.renameTo(REQUEST_FILE)) {
                REQUEST_FILE.delete();
                if (!temp.renameTo(REQUEST_FILE)) {
                    return new RequestResult(false, "无法向宿主发出请求");
                }
                REQUEST_FILE.setReadable(true, false);
                REQUEST_FILE.setWritable(true, false);
            }
        } catch (Exception e) {
            return new RequestResult(false, "无法写入请求：" + e.getMessage());
        }

        long deadline = System.currentTimeMillis() + REQUEST_TIMEOUT_MS;
        while (System.currentTimeMillis() < deadline) {
            if (Thread.currentThread().isInterrupted()) {
                return new RequestResult(false, "导入已取消");
            }
            if (RESULT_FILE.isFile()) {
                try {
                    JSONObject result = new JSONObject(readText(RESULT_FILE));
                    if (id.equals(result.optString("id"))) {
                        return new RequestResult(
                                result.optBoolean("ok", false),
                                result.optString("message", "")
                        );
                    }
                } catch (Exception ignored) {
                    // The host may be replacing the result file.
                }
            }
            sleep(350);
        }
        return new RequestResult(false, "宿主没有响应，请确认虚拟机仍在运行");
    }

    private static String readText(File file) throws Exception {
        try (FileInputStream input = new FileInputStream(file)) {
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            int read;
            while ((read = input.read(buffer)) != -1) output.write(buffer, 0, read);
            return new String(output.toByteArray(), StandardCharsets.UTF_8);
        }
    }

    private static void writePublic(File file, String text) throws Exception {
        try (FileOutputStream output = new FileOutputStream(file)) {
            output.write(text.getBytes(StandardCharsets.UTF_8));
            output.flush();
        }
        file.setReadable(true, false);
        file.setWritable(true, false);
    }

    private static void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private int dp(int value) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, value, getResources().getDisplayMetrics()));
    }

    private final class AppAdapter extends BaseAdapter {
        @Override
        public int getCount() {
            return visibleApps.size();
        }

        @Override
        public Object getItem(int position) {
            return visibleApps.get(position);
        }

        @Override
        public long getItemId(int position) {
            return position;
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            ViewHolder holder;
            if (convertView == null) {
                LinearLayout row = new LinearLayout(ImportActivity.this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(dp(14), dp(12), dp(10), dp(12));
                row.setBackgroundColor(Color.WHITE);

                ImageView icon = new ImageView(ImportActivity.this);
                LinearLayout.LayoutParams iconParams = new LinearLayout.LayoutParams(dp(48), dp(48));
                row.addView(icon, iconParams);

                LinearLayout textColumn = new LinearLayout(ImportActivity.this);
                textColumn.setOrientation(LinearLayout.VERTICAL);
                LinearLayout.LayoutParams textParams = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                textParams.setMargins(dp(12), 0, dp(8), 0);
                row.addView(textColumn, textParams);

                TextView label = new TextView(ImportActivity.this);
                label.setTextColor(0xFF142033);
                label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
                label.setSingleLine(true);
                label.setEllipsize(TextUtils.TruncateAt.END);
                textColumn.addView(label);

                TextView detail = new TextView(ImportActivity.this);
                detail.setTextColor(0xFF5F6B7A);
                detail.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
                detail.setSingleLine(true);
                detail.setEllipsize(TextUtils.TruncateAt.END);
                detail.setPadding(0, dp(2), 0, 0);
                textColumn.addView(detail);

                CheckBox check = new CheckBox(ImportActivity.this);
                check.setButtonTintList(android.content.res.ColorStateList.valueOf(0xFF3F6FB6));
                row.addView(check);

                holder = new ViewHolder();
                holder.icon = icon;
                holder.label = label;
                holder.detail = detail;
                holder.check = check;
                row.setTag(holder);
                convertView = row;
            } else {
                holder = (ViewHolder) convertView.getTag();
            }

            HostApp app = visibleApps.get(position);
            if (app.icon != null) holder.icon.setImageBitmap(app.icon);
            else holder.icon.setImageResource(android.R.drawable.sym_def_app_icon);
            holder.label.setText(app.label);
            holder.detail.setText(app.packageName + " · API " + app.targetSdk);
            holder.check.setOnCheckedChangeListener(null);
            holder.check.setChecked(selected.contains(app.packageName));
            holder.check.setEnabled(!busy);
            holder.check.setOnCheckedChangeListener((buttonView, isChecked) -> {
                if (isChecked) selected.add(app.packageName);
                else selected.remove(app.packageName);
                updateImportButton();
            });
            convertView.setOnClickListener(v -> {
                if (busy) return;
                holder.check.setChecked(!holder.check.isChecked());
            });
            return convertView;
        }
    }

    private static final class ViewHolder {
        ImageView icon;
        TextView label;
        TextView detail;
        CheckBox check;
    }

    private static final class HostApp {
        String packageName;
        String label;
        int targetSdk;
        Bitmap icon;
    }

    private static final class RequestResult {
        final boolean ok;
        final String message;

        RequestResult(boolean ok, String message) {
            this.ok = ok;
            this.message = message;
        }
    }
}
