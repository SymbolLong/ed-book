package com.edbook.scroll;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.drawable.ColorDrawable;
import android.net.Uri;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.PopupWindow;
import android.widget.SeekBar;
import android.widget.ArrayAdapter;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.widget.SwitchCompat;

import com.edbook.scroll.utils.FileManager;
import com.edbook.scroll.utils.SettingsManager;

import java.util.List;
import java.util.Random;

/**
 * 设置弹窗
 */
public class SettingsPopup {
    private Random random;
    private static final int REQUEST_CODE_IMPORT_FILE = 1001;
    
    private PopupWindow popupWindow;
    private Activity activity;
    private SettingsManager settingsManager;
    
    private SeekBar speedSeekBar;
    private TextView speedValueText;
    private SeekBar fontSizeSeekBar;
    private TextView fontSizeValueText;
    private Spinner directionSpinner;
    private SwitchCompat rememberPositionSwitch;
    private Button importButton;
    private Button confirmButton;
    private Button backButton;
    
    private OnImportFileListener onImportFileListener;
    private OnSettingsChangedListener onSettingsChangedListener;
    private OnPopupStateChangeListener onPopupStateChangeListener;
    
    /**
     * 文件导入监听器
     */
    public interface OnImportFileListener {
        void onImportFileRequest();
    }
    
    /**
     * 设置更改监听器
     */
    public interface OnSettingsChangedListener {
        void onSettingsChanged();
    }
    
    /**
     * 弹窗状态变化监听器
     */
    public interface OnPopupStateChangeListener {
        void onPopupShown();
        void onPopupDismissed();
    }
    
    public SettingsPopup(Activity activity) {
        this.activity = activity;
        this.settingsManager = new SettingsManager(activity);
        this.random = new Random();
        initPopup();
    }
    
    /**
     * 设置文件导入监听器
     */
    public void setOnImportFileListener(OnImportFileListener listener) {
        this.onImportFileListener = listener;
    }
    
    /**
     * 设置设置更改监听器
     */
    public void setOnSettingsChangedListener(OnSettingsChangedListener listener) {
        this.onSettingsChangedListener = listener;
    }
    
    /**
     * 设置弹窗状态变化监听器
     */
    public void setOnPopupStateChangeListener(OnPopupStateChangeListener listener) {
        this.onPopupStateChangeListener = listener;
    }
    
    /**
     * 初始化弹窗
     */
    private void initPopup() {
        LayoutInflater inflater = LayoutInflater.from(activity);
        View popupView = inflater.inflate(R.layout.popup_settings, null);
        
        // 创建 PopupWindow，设置宽高和焦点
        int width = (int) (activity.getResources().getDisplayMetrics().widthPixels * 0.9);
        int height = (int) (activity.getResources().getDisplayMetrics().heightPixels * 0.8);
        
        popupWindow = new PopupWindow(
                popupView,
                width,
                height,
                true
        );
        
        // 设置背景和外部可点击关闭
        popupWindow.setBackgroundDrawable(new ColorDrawable(android.graphics.Color.TRANSPARENT));
        popupWindow.setOutsideTouchable(true);
        popupWindow.setFocusable(true);
        
        // 设置关闭监听器，确保点击外部区域关闭时也能触发回调
        popupWindow.setOnDismissListener(() -> {
            if (onPopupStateChangeListener != null) {
                onPopupStateChangeListener.onPopupDismissed();
            }
        });
        
        initViews(popupView);
        loadSettings();
    }
    
    /**
     * 初始化视图
     */
    private void initViews(View rootView) {
        speedSeekBar = rootView.findViewById(R.id.seekbar_speed);
        speedValueText = rootView.findViewById(R.id.tv_speed_value);
        fontSizeSeekBar = rootView.findViewById(R.id.seekbar_font_size);
        fontSizeValueText = rootView.findViewById(R.id.tv_font_size_value);
        directionSpinner = rootView.findViewById(R.id.spinner_direction);
        rememberPositionSwitch = rootView.findViewById(R.id.switch_remember_position);
        importButton = rootView.findViewById(R.id.btn_import);
        confirmButton = rootView.findViewById(R.id.btn_confirm);
        backButton = rootView.findViewById(R.id.btn_back);
        
        // 滚动速度设置（100-300像素/秒）
        speedSeekBar.setMax(200);
        speedSeekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                float speed = 100 + progress;
                speedValueText.setText(String.format("%.0f 像素/秒", speed));
            }
            
            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {}
            
            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {}
        });
        
        // 字体大小设置（50-122sp）
        fontSizeSeekBar.setMax(72);
        fontSizeSeekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                float size = 50 + progress;
                fontSizeValueText.setText(String.format("%.0f sp", size));
            }
            
            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {}
            
            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {}
        });
        
        // 导入文件
        importButton.setOnClickListener(v -> {
            if (onImportFileListener != null) {
                onImportFileListener.onImportFileRequest();
            }
        });
        
        // 确认按钮
        confirmButton.setOnClickListener(v -> {
            saveSettings();
            Toast.makeText(activity, "设置已保存", Toast.LENGTH_SHORT).show();
            dismiss();
            // 通知 MainActivity 设置已更改，需要重新应用
            if (onSettingsChangedListener != null) {
                onSettingsChangedListener.onSettingsChanged();
            }
        });
        
        // 返回按钮
        backButton.setOnClickListener(v -> dismiss());
        
        // 应用多彩样式到标题和按钮
        applyColorfulStyles(rootView);
    }
    
    /**
     * 生成随机颜色（确保与深色背景有足够对比度）
     */
    private int generateRandomColor() {
        int r = random.nextInt(256);
        int g = random.nextInt(256);
        int b = random.nextInt(256);
        
        // 如果所有分量都太暗（都 < 128），则随机选择一个分量提升到至少128
        if (r < 128 && g < 128 && b < 128) {
            int component = random.nextInt(3);
            if (component == 0) {
                r = 128 + random.nextInt(128); // 128-255
            } else if (component == 1) {
                g = 128 + random.nextInt(128); // 128-255
            } else {
                b = 128 + random.nextInt(128); // 128-255
            }
        }
        
        return android.graphics.Color.rgb(r, g, b);
    }
    
    /**
     * 应用多彩样式到标题和按钮
     */
    private void applyColorfulStyles(View rootView) {
        // 为所有标题TextView设置随机颜色
        TextView scrollSpeedLabel = rootView.findViewById(R.id.tv_scroll_speed_label);
        TextView fontSizeLabel = rootView.findViewById(R.id.tv_font_size_label);
        TextView scrollDirectionLabel = rootView.findViewById(R.id.tv_scroll_direction_label);
        TextView rememberPositionLabel = rootView.findViewById(R.id.tv_remember_position_label);
        TextView importFileLabel = rootView.findViewById(R.id.tv_import_file_label);
        
        if (scrollSpeedLabel != null) {
            scrollSpeedLabel.setTextColor(generateRandomColor());
        }
        if (fontSizeLabel != null) {
            fontSizeLabel.setTextColor(generateRandomColor());
        }
        if (scrollDirectionLabel != null) {
            scrollDirectionLabel.setTextColor(generateRandomColor());
        }
        if (rememberPositionLabel != null) {
            rememberPositionLabel.setTextColor(generateRandomColor());
        }
        if (importFileLabel != null) {
            importFileLabel.setTextColor(generateRandomColor());
        }
        
        // 为按钮设置多彩背景
        if (importButton != null) {
            int importColor = generateRandomColor();
            importButton.setBackgroundColor(importColor);
            importButton.setTextColor(android.graphics.Color.WHITE);
        }
        if (confirmButton != null) {
            int confirmColor = generateRandomColor();
            confirmButton.setBackgroundColor(confirmColor);
            confirmButton.setTextColor(android.graphics.Color.WHITE);
        }
        if (backButton != null) {
            int backColor = generateRandomColor();
            backButton.setBackgroundColor(backColor);
            backButton.setTextColor(android.graphics.Color.WHITE);
        }
    }
    
    /**
     * 加载当前设置
     */
    private void loadSettings() {
        // 滚动速度
        float speed = settingsManager.getScrollSpeed();
        // 如果速度小于100，设置为100（兼容旧数据）
        if (speed < 100) {
            speed = 100;
            settingsManager.setScrollSpeed(speed);
        }
        speedSeekBar.setProgress((int)(speed - 100));
        speedValueText.setText(String.format("%.0f 像素/秒", speed));
        
        // 字体大小
        float fontSize = settingsManager.getFontSize();
        // 如果字体大小小于50，设置为50（兼容旧数据）
        if (fontSize < 50) {
            fontSize = 50;
            settingsManager.setFontSize(fontSize);
        }
        fontSizeSeekBar.setProgress((int)(fontSize - 50));
        fontSizeValueText.setText(String.format("%.0f sp", fontSize));
        
        // 滚动方向
        ArrayAdapter<CharSequence> adapter = ArrayAdapter.createFromResource(
            activity,
            R.array.scroll_directions,
            android.R.layout.simple_spinner_item
        );
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        directionSpinner.setAdapter(adapter);
        int direction = settingsManager.getScrollDirection();
        // 如果之前选择的是左右(2)或右左(3)，重置为上下(0)
        if (direction >= 2) {
            direction = 0;
            settingsManager.setScrollDirection(direction);
        }
        directionSpinner.setSelection(direction);
        
        // 记忆位置开关
        boolean rememberPosition = settingsManager.isRememberPosition();
        rememberPositionSwitch.setChecked(rememberPosition);
    }
    
    /**
     * 保存设置
     */
    private void saveSettings() {
        float speed = 100 + speedSeekBar.getProgress();
        settingsManager.setScrollSpeed(speed);
        
        float fontSize = 50 + fontSizeSeekBar.getProgress();
        settingsManager.setFontSize(fontSize);
        
        int direction = directionSpinner.getSelectedItemPosition();
        settingsManager.setScrollDirection(direction);
        
        // 保存记忆位置开关状态
        boolean rememberPosition = rememberPositionSwitch.isChecked();
        boolean oldRememberPosition = settingsManager.isRememberPosition();
        settingsManager.setRememberPosition(rememberPosition);
        
        // 如果关闭记忆位置，清除所有书籍的阅读进度
        if (!rememberPosition && oldRememberPosition) {
            // 从开启变为关闭，清理所有书籍的阅读进度
            List<String> bookList = FileManager.getBookList(activity);
            for (String bookName : bookList) {
                settingsManager.clearScrollPosition(bookName);
            }
        }
    }
    
    /**
     * 显示弹窗
     */
    public void show(View anchor) {
        if (popupWindow != null && !popupWindow.isShowing()) {
            popupWindow.showAtLocation(anchor, Gravity.CENTER, 0, 0);
            // 通知弹窗已显示
            if (onPopupStateChangeListener != null) {
                onPopupStateChangeListener.onPopupShown();
            }
        }
    }
    
    /**
     * 关闭弹窗
     */
    public void dismiss() {
        if (popupWindow != null && popupWindow.isShowing()) {
            popupWindow.dismiss();
            // 注意：onPopupDismissed 会在 OnDismissListener 中自动调用，这里不需要重复调用
        }
    }
    
    /**
     * 是否正在显示
     */
    public boolean isShowing() {
        return popupWindow != null && popupWindow.isShowing();
    }
    
    /**
     * 处理文件导入结果（由 MainActivity 调用）
     */
    public void handleImportFileResult(Uri uri) {
        if (uri != null) {
            importFile(uri);
        }
    }
    
    /**
     * 导入文件
     */
    private void importFile(Uri uri) {
        final Activity activityContext = this.activity;
        new Thread(() -> {
            try {
                java.io.InputStream inputStream = activityContext.getContentResolver().openInputStream(uri);
                if (inputStream == null) {
                    activity.runOnUiThread(() -> Toast.makeText(activityContext, "无法读取文件", Toast.LENGTH_SHORT).show());
                    return;
                }
                
                // 获取文件名
                String fileName = getFileName(activityContext, uri);
                if (fileName == null || !fileName.endsWith(".txt")) {
                    fileName = "imported_" + System.currentTimeMillis() + ".txt";
                }
                
                // 保存为 final 变量，以便在 lambda 中使用
                final String finalFileName = fileName;
                
                // 创建临时文件
                java.io.File tempFile = new java.io.File(activityContext.getCacheDir(), finalFileName);
                java.io.FileOutputStream outputStream = new java.io.FileOutputStream(tempFile);
                
                byte[] buffer = new byte[8192];
                int length;
                while ((length = inputStream.read(buffer)) > 0) {
                    outputStream.write(buffer, 0, length);
                }
                
                inputStream.close();
                outputStream.close();
                
                // 导入到books目录
                boolean success = FileManager.importFile(activityContext, tempFile);
                tempFile.delete();
                
                final boolean finalSuccess = success;
                activity.runOnUiThread(() -> {
                    if (finalSuccess) {
                        Toast.makeText(activityContext, "文件导入成功", Toast.LENGTH_SHORT).show();
                        // 设置为当前书籍
                        settingsManager.setCurrentBook(finalFileName);
                    } else {
                        Toast.makeText(activityContext, "文件导入失败（可能文件过大或为空）", Toast.LENGTH_SHORT).show();
                    }
                });
            } catch (Exception e) {
                final Exception finalException = e;
                activity.runOnUiThread(() -> Toast.makeText(activityContext, "导入文件时出错: " + finalException.getMessage(), Toast.LENGTH_SHORT).show());
            }
        }).start();
    }
    
    /**
     * 获取文件名
     */
    private String getFileName(Context context, Uri uri) {
        String result = null;
        if (uri.getScheme().equals("content")) {
            try (android.database.Cursor cursor = context.getContentResolver().query(uri, null, null, null, null)) {
                if (cursor != null && cursor.moveToFirst()) {
                    int nameIndex = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME);
                    if (nameIndex >= 0) {
                        result = cursor.getString(nameIndex);
                    }
                }
            }
        }
        if (result == null) {
            result = uri.getPath();
            int cut = result.lastIndexOf('/');
            if (cut != -1) {
                result = result.substring(cut + 1);
            }
        }
        return result;
    }
}

