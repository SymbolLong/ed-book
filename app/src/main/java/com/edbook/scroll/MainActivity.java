package com.edbook.scroll;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.Button;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.edbook.scroll.utils.FileManager;
import com.edbook.scroll.utils.SettingsManager;
import com.edbook.scroll.view.ScrollTextView;

import java.util.List;

/**
 * 主滚动界面
 */
public class MainActivity extends AppCompatActivity {
    private static final int REQUEST_CODE_IMPORT_FILE = 1001;
    
    private ScrollTextView scrollTextView;
    private Button settingsButton;
    private SettingsManager settingsManager;
    private Handler handler;
    private SettingsPopup settingsPopup;
    private boolean wasScrollingBeforePopup = false; // 记录弹窗显示前的滚动状态
    
    // 数据块相关
    private List<String> chunkList; // 当前书籍的分块列表
    private int currentChunkIndex = 0; // 当前分块索引
    private String currentBookName = ""; // 当前书籍名称
    
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        
        settingsManager = new SettingsManager(this);
        handler = new Handler(Looper.getMainLooper());
        
        initViews();
        
        // 优化：在后台线程初始化样例文件，避免阻塞主线程
        new Thread(() -> {
            FileManager.initSampleFiles(this);
            handler.post(() -> {
                loadBook();
            });
        }).start();
    }
    
    private void initViews() {
        scrollTextView = findViewById(R.id.scroll_text_view);
        settingsButton = findViewById(R.id.btn_settings);
        
        // 初始化设置弹窗
        settingsPopup = new SettingsPopup(this);
        settingsPopup.setOnImportFileListener(() -> {
            // 打开文件选择器
            Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
            intent.setType("*/*");
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            try {
                startActivityForResult(Intent.createChooser(intent, "选择文件"), REQUEST_CODE_IMPORT_FILE);
            } catch (android.content.ActivityNotFoundException ex) {
                Toast.makeText(this, "未找到文件管理器", Toast.LENGTH_SHORT).show();
            }
        });
        settingsPopup.setOnSettingsChangedListener(() -> {
            // 设置更改后，重新应用设置并重新加载书籍
            applySettings();
            loadBook();
        });
        settingsPopup.setOnPopupStateChangeListener(new SettingsPopup.OnPopupStateChangeListener() {
            @Override
            public void onPopupShown() {
                // 弹窗显示时，暂停滚动
                if (scrollTextView != null) {
                    // 检查当前是否在滚动
                    wasScrollingBeforePopup = scrollTextView.isScrolling();
                    if (wasScrollingBeforePopup) {
                        scrollTextView.stopScroll();
                    }
                }
            }
            
            @Override
            public void onPopupDismissed() {
                // 弹窗关闭时，恢复滚动（如果之前是滚动状态）
                if (scrollTextView != null && wasScrollingBeforePopup) {
                    scrollTextView.startScroll();
                }
            }
        });
        
        // 应用设置
        applySettings();
        
        // 设置按钮点击事件
        settingsButton.setOnClickListener(v -> {
            if (settingsPopup != null) {
                settingsPopup.show(settingsButton);
            }
        });
        
        // 点击屏幕暂停/继续
        scrollTextView.setOnClickListener(v -> {
                if (scrollTextView != null) {
                    scrollTextView.togglePause();
            }
        });
        
        // 设置数据块加载回调
        scrollTextView.setChunkLoadCallback(() -> {
            return loadNextChunk();
        });
    }
    
    /**
     * 加载书籍内容
     */
    private void loadBook() {
        String currentBook = settingsManager.getCurrentBook();
        if (currentBook.isEmpty()) {
            // 如果没有当前书籍，尝试加载第一本书
            List<String> bookList = FileManager.getBookList(this);
            if (!bookList.isEmpty()) {
                currentBook = bookList.get(0);
                settingsManager.setCurrentBook(currentBook);
            } else {
                Toast.makeText(this, "请先导入书籍文件", Toast.LENGTH_SHORT).show();
                return;
            }
        }
        
        // 保存当前书籍名称
        currentBookName = currentBook;
        
        // 保存为 final 变量，以便在 lambda 中使用
        final String finalCurrentBook = currentBook;
        final MainActivity activity = this;
        
        // 在后台线程加载文件
        new Thread(() -> {
            String content = FileManager.readTextFile(activity, finalCurrentBook);
            
            // 如果文件较大，尝试使用分块
            if (content.length() > 100000) {
                List<String> chunks = FileManager.splitFile(activity, finalCurrentBook);
                if (!chunks.isEmpty()) {
                    // 保存分块列表
                    handler.post(() -> {
                        chunkList = chunks;
                        currentChunkIndex = 0;
                    });
                    // 加载第一个分块
                    content = FileManager.readChunkFile(activity, chunks.get(0));
                } else {
                    // 拆分失败，清空分块列表
                    handler.post(() -> {
                        chunkList = null;
                        currentChunkIndex = 0;
                    });
                }
            } else {
                // 文件较小，不需要分块
                handler.post(() -> {
                    chunkList = null;
                    currentChunkIndex = 0;
                });
            }
            
            final String finalContent = content;
            handler.post(() -> {
                if (finalContent.isEmpty()) {
                    Toast.makeText(this, "文件为空或读取失败", Toast.LENGTH_SHORT).show();
                } else {
                    // 使用ScrollTextView进行垂直滚动
                        scrollTextView.setText(finalContent);
                        // 恢复滚动位置（在设置文本后）
                        restoreScrollPosition();
                        scrollTextView.startScroll();
                }
            });
        }).start();
    }
    
    /**
     * 加载下一个数据块
     * @return true 表示成功加载下一个数据块，false 表示没有更多数据块
     */
    private boolean loadNextChunk() {
        if (chunkList == null || chunkList.isEmpty()) {
            android.util.Log.d("MainActivity", "没有分块列表，无法加载下一个数据块");
            return false;
        }
        
        currentChunkIndex++;
        if (currentChunkIndex >= chunkList.size()) {
            android.util.Log.d("MainActivity", "所有数据块都已加载完毕");
            return false;
        }
        
        // 在后台线程加载下一个分块
        final MainActivity activity = this;
        final String nextChunkFileName = chunkList.get(currentChunkIndex);
        
        new Thread(() -> {
            String content = FileManager.readChunkFile(activity, nextChunkFileName);
            
            final String finalContent = content;
            handler.post(() -> {
                if (finalContent.isEmpty()) {
                    android.util.Log.e("MainActivity", "加载分块失败: " + nextChunkFileName);
                    // 即使加载失败，也返回true，避免无限重试
                    return;
                } else {
                    android.util.Log.d("MainActivity", String.format("成功加载下一个数据块: %d/%d, 文件名: %s", 
                            currentChunkIndex + 1, chunkList.size(), nextChunkFileName));
                    // 使用ScrollTextView进行垂直滚动
                        scrollTextView.setText(finalContent);
                        scrollTextView.setScrollPosition(0);
                }
            });
        }).start();
        
        return true;
    }
    
    /**
     * 应用设置
     */
    private void applySettings() {
        int scrollDirection = settingsManager.getScrollDirection();
        float scrollSpeed = settingsManager.getScrollSpeed();
        float fontSize = settingsManager.getFontSize();
        
        // 显示ScrollTextView，应用垂直滚动设置
            scrollTextView.setVisibility(View.VISIBLE);
            scrollTextView.setScrollSpeed(scrollSpeed);
            scrollTextView.setFontSize(fontSize);
            scrollTextView.setScrollDirection(scrollDirection);
    }
    
    @Override
    protected void onResume() {
        super.onResume();
        // 重新应用设置（可能从设置页面返回）
        applySettings();
        
        String text = scrollTextView.getText();
        
        if (text != null && !text.isEmpty()) {
            // 如果记忆位置功能被关闭，清除保存的位置
            if (!settingsManager.isRememberPosition()) {
                String currentBook = settingsManager.getCurrentBook();
                if (!currentBook.isEmpty()) {
                    settingsManager.clearScrollPosition(currentBook);
                }
            }
            
                scrollTextView.startScroll();
        }
    }
    
    @Override
    protected void onPause() {
        super.onPause();
        
            scrollTextView.stopScroll();
        
        // 保存滚动位置（如果启用记忆位置功能）
        if (settingsManager.isRememberPosition()) {
            String currentBook = settingsManager.getCurrentBook();
            if (!currentBook.isEmpty()) {
                // 使用ScrollTextView获取位置和行索引
                float position = scrollTextView.getScrollPosition();
                int lineIndex = scrollTextView.getCurrentLineIndex();
                
                // 保存数据块索引、行索引和滚动位置
                int chunkIndex = currentChunkIndex;
                settingsManager.saveScrollPosition(currentBook, chunkIndex, lineIndex, position);
                android.util.Log.d("MainActivity", String.format("保存进度: 书籍=%s, 数据块=%d, 行索引=%d, 位置=%.2f", 
                        currentBook, chunkIndex, lineIndex, position));
            }
        }
    }
    
    /**
     * 恢复滚动位置（包括数据块、行索引和滚动位置）
     */
    private void restoreScrollPosition() {
        if (!settingsManager.isRememberPosition()) {
            return;
        }
        
        String currentBook = settingsManager.getCurrentBook();
        if (currentBook.isEmpty()) {
            return;
        }
        
        // 获取保存的数据块索引、行索引和滚动位置
        int savedChunkIndex = settingsManager.getChunkIndex(currentBook);
        int savedLineIndex = settingsManager.getLineIndex(currentBook);
        float savedPosition = settingsManager.getScrollPosition(currentBook);
        
        android.util.Log.d("MainActivity", String.format("恢复进度: 书籍=%s, 数据块=%d, 行索引=%d, 位置=%.2f", 
                currentBook, savedChunkIndex, savedLineIndex, savedPosition));
        
        // 如果有保存的数据块索引，且当前有分块列表，尝试加载对应的数据块
        if (savedChunkIndex >= 0 && chunkList != null && !chunkList.isEmpty()) {
            if (savedChunkIndex < chunkList.size()) {
                // 需要加载对应的数据块
                if (savedChunkIndex != currentChunkIndex) {
                    android.util.Log.d("MainActivity", String.format("需要加载数据块 %d（当前是 %d）", 
                            savedChunkIndex, currentChunkIndex));
                    
                    // 在后台线程加载对应的数据块
                    final MainActivity activity = this;
                    final String chunkFileName = chunkList.get(savedChunkIndex);
                    final int finalChunkIndex = savedChunkIndex;
                    final int finalLineIndex = savedLineIndex;
                    final float finalPosition = savedPosition;
                    
                    new Thread(() -> {
                        String content = FileManager.readChunkFile(activity, chunkFileName);
                        
                        final String finalContent = content;
                        handler.post(() -> {
                            if (finalContent.isEmpty()) {
                                android.util.Log.e("MainActivity", "恢复进度：加载数据块失败: " + chunkFileName);
                                // 加载失败，使用当前位置
                                if (!Float.isNaN(finalPosition)) {
                                        scrollTextView.setScrollPosition(finalPosition);
                                }
                            } else {
                                android.util.Log.d("MainActivity", String.format("恢复进度：成功加载数据块 %d", finalChunkIndex));
                                currentChunkIndex = finalChunkIndex;
                                
                                // 恢复行索引和滚动位置（使用ScrollTextView进行垂直滚动）
                                    scrollTextView.setText(finalContent);
                                    if (finalLineIndex >= 0) {
                                        scrollTextView.setCurrentLineIndex(finalLineIndex);
                                    }
                                    if (!Float.isNaN(finalPosition)) {
                                        scrollTextView.setScrollPosition(finalPosition);
                                }
                            }
                        });
                    }).start();
                    return; // 异步加载，不继续执行
                } else {
                    // 当前数据块就是目标数据块，直接恢复行索引和位置
                    android.util.Log.d("MainActivity", "当前数据块就是目标数据块，直接恢复行索引和位置");
                }
            } else {
                android.util.Log.w("MainActivity", String.format("保存的数据块索引 %d 超出范围（总数：%d）", 
                        savedChunkIndex, chunkList.size()));
            }
        }
        
        // 恢复行索引和滚动位置（使用ScrollTextView进行垂直滚动）
            if (savedLineIndex >= 0) {
                scrollTextView.setCurrentLineIndex(savedLineIndex);
            }
            if (!Float.isNaN(savedPosition)) {
                scrollTextView.setScrollPosition(savedPosition);
        }
    }
    
    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        
        if (requestCode == REQUEST_CODE_IMPORT_FILE && resultCode == Activity.RESULT_OK) {
            if (data != null && data.getData() != null) {
                Uri uri = data.getData();
                if (settingsPopup != null) {
                    settingsPopup.handleImportFileResult(uri);
                    // 文件导入成功后，重新加载书籍
                    loadBook();
                }
            }
        }
    }
}

