package com.edbook.scroll;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.SeekBar;
import android.widget.ArrayAdapter;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.widget.SwitchCompat;

import androidx.appcompat.app.AppCompatActivity;

import com.edbook.scroll.utils.FileManager;
import com.edbook.scroll.utils.SettingsManager;

import java.util.List;

/**
 * 设置界面
 */
public class SettingsActivity extends AppCompatActivity {
    private static final int REQUEST_CODE_IMPORT_FILE = 1001;
    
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
    
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settings);
        
        settingsManager = new SettingsManager(this);
        
        initViews();
        loadSettings();
    }
    
    private void initViews() {
        speedSeekBar = findViewById(R.id.seekbar_speed);
        speedValueText = findViewById(R.id.tv_speed_value);
        fontSizeSeekBar = findViewById(R.id.seekbar_font_size);
        fontSizeValueText = findViewById(R.id.tv_font_size_value);
        directionSpinner = findViewById(R.id.spinner_direction);
        rememberPositionSwitch = findViewById(R.id.switch_remember_position);
        importButton = findViewById(R.id.btn_import);
        confirmButton = findViewById(R.id.btn_confirm);
        backButton = findViewById(R.id.btn_back);
        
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
            Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
            intent.setType("*/*");
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            try {
                startActivityForResult(Intent.createChooser(intent, "选择文件"), REQUEST_CODE_IMPORT_FILE);
            } catch (android.content.ActivityNotFoundException ex) {
                Toast.makeText(this, "未找到文件管理器", Toast.LENGTH_SHORT).show();
            }
        });
        
        // 确认按钮
        confirmButton.setOnClickListener(v -> {
            saveSettings();
            Toast.makeText(this, "设置已保存", Toast.LENGTH_SHORT).show();
            finish();
        });
        
        // 返回按钮
        backButton.setOnClickListener(v -> finish());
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
            this,
            R.array.scroll_directions,
            android.R.layout.simple_spinner_item
        );
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        directionSpinner.setAdapter(adapter);
        int direction = settingsManager.getScrollDirection();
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
            List<String> bookList = FileManager.getBookList(this);
            for (String bookName : bookList) {
                settingsManager.clearScrollPosition(bookName);
            }
        }
    }
    
    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        
        if (requestCode == REQUEST_CODE_IMPORT_FILE && resultCode == Activity.RESULT_OK) {
            if (data != null && data.getData() != null) {
                Uri uri = data.getData();
                importFile(uri);
            }
        }
    }
    
    /**
     * 导入文件
     */
    private void importFile(Uri uri) {
        final SettingsActivity activity = this;
        new Thread(() -> {
            try {
                java.io.InputStream inputStream = activity.getContentResolver().openInputStream(uri);
                if (inputStream == null) {
                    runOnUiThread(() -> Toast.makeText(activity, "无法读取文件", Toast.LENGTH_SHORT).show());
                    return;
                }
                
                // 获取文件名
                String fileName = getFileName(activity, uri);
                if (fileName == null || !fileName.endsWith(".txt")) {
                    fileName = "imported_" + System.currentTimeMillis() + ".txt";
                }
                
                // 保存为 final 变量，以便在 lambda 中使用
                final String finalFileName = fileName;
                
                // 创建临时文件
                java.io.File tempFile = new java.io.File(activity.getCacheDir(), finalFileName);
                java.io.FileOutputStream outputStream = new java.io.FileOutputStream(tempFile);
                
                byte[] buffer = new byte[8192];
                int length;
                while ((length = inputStream.read(buffer)) > 0) {
                    outputStream.write(buffer, 0, length);
                }
                
                inputStream.close();
                outputStream.close();
                
                // 导入到books目录
                boolean success = FileManager.importFile(activity, tempFile);
                tempFile.delete();
                
                final boolean finalSuccess = success;
                runOnUiThread(() -> {
                    if (finalSuccess) {
                        Toast.makeText(activity, "文件导入成功", Toast.LENGTH_SHORT).show();
                        // 设置为当前书籍
                        settingsManager.setCurrentBook(finalFileName);
                    } else {
                        Toast.makeText(activity, "文件导入失败（可能文件过大或为空）", Toast.LENGTH_SHORT).show();
                    }
                });
            } catch (Exception e) {
                final Exception finalException = e;
                runOnUiThread(() -> Toast.makeText(activity, "导入文件时出错: " + finalException.getMessage(), Toast.LENGTH_SHORT).show());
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

