package com.edbook.scroll.utils;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * 设置管理类
 */
public class SettingsManager {
    private static final String PREFS_NAME = "scroll_settings";
    private static final String KEY_SCROLL_SPEED = "scroll_speed";
    private static final String KEY_FONT_SIZE = "font_size";
    private static final String KEY_SCROLL_DIRECTION = "scroll_direction";
    private static final String KEY_CURRENT_BOOK = "current_book";
    private static final String KEY_REMEMBER_POSITION = "remember_position"; // 记忆位置开关
    
    // 默认值
    private static final float DEFAULT_SCROLL_SPEED = 100f; // 像素/秒
    private static final float DEFAULT_FONT_SIZE = 50f; // sp
    private static final int DEFAULT_DIRECTION = 0; // 0:上下, 1:下上, 2:左右, 3:右左
    private static final boolean DEFAULT_REMEMBER_POSITION = true; // 默认开启记忆位置
    
    private SharedPreferences prefs;
    
    public SettingsManager(Context context) {
        prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }
    
    public float getScrollSpeed() {
        return prefs.getFloat(KEY_SCROLL_SPEED, DEFAULT_SCROLL_SPEED);
    }
    
    public void setScrollSpeed(float speed) {
        prefs.edit().putFloat(KEY_SCROLL_SPEED, speed).apply();
    }
    
    public float getFontSize() {
        return prefs.getFloat(KEY_FONT_SIZE, DEFAULT_FONT_SIZE);
    }
    
    public void setFontSize(float size) {
        prefs.edit().putFloat(KEY_FONT_SIZE, size).apply();
    }
    
    public int getScrollDirection() {
        return prefs.getInt(KEY_SCROLL_DIRECTION, DEFAULT_DIRECTION);
    }
    
    public void setScrollDirection(int direction) {
        prefs.edit().putInt(KEY_SCROLL_DIRECTION, direction).apply();
    }
    
    public String getCurrentBook() {
        return prefs.getString(KEY_CURRENT_BOOK, "");
    }
    
    public void setCurrentBook(String bookName) {
        prefs.edit().putString(KEY_CURRENT_BOOK, bookName).apply();
    }
    
    /**
     * 获取是否启用记忆位置功能
     */
    public boolean isRememberPosition() {
        return prefs.getBoolean(KEY_REMEMBER_POSITION, DEFAULT_REMEMBER_POSITION);
    }
    
    /**
     * 设置是否启用记忆位置功能
     */
    public void setRememberPosition(boolean enabled) {
        prefs.edit().putBoolean(KEY_REMEMBER_POSITION, enabled).apply();
    }
    
    /**
     * 保存指定书籍的滚动位置（包含数据块索引、行索引和滚动位置）
     */
    public void saveScrollPosition(String bookName, int chunkIndex, int lineIndex, float position) {
        if (bookName == null || bookName.isEmpty()) {
            return;
        }
        String keyPosition = "scroll_position_" + bookName;
        String keyChunkIndex = "scroll_chunk_index_" + bookName;
        String keyLineIndex = "scroll_line_index_" + bookName;
        prefs.edit()
                .putFloat(keyPosition, position)
                .putInt(keyChunkIndex, chunkIndex)
                .putInt(keyLineIndex, lineIndex)
                .apply();
    }
    
    /**
     * 获取指定书籍的滚动位置
     * @return 滚动位置，如果不存在则返回 Float.NaN
     */
    public float getScrollPosition(String bookName) {
        if (bookName == null || bookName.isEmpty()) {
            return Float.NaN;
        }
        String key = "scroll_position_" + bookName;
        return prefs.getFloat(key, Float.NaN);
    }
    
    /**
     * 获取指定书籍的数据块索引
     * @return 数据块索引，如果不存在则返回 -1
     */
    public int getChunkIndex(String bookName) {
        if (bookName == null || bookName.isEmpty()) {
            return -1;
        }
        String key = "scroll_chunk_index_" + bookName;
        return prefs.getInt(key, -1);
    }
    
    /**
     * 获取指定书籍的行索引
     * @return 行索引，如果不存在则返回 -1
     */
    public int getLineIndex(String bookName) {
        if (bookName == null || bookName.isEmpty()) {
            return -1;
        }
        String key = "scroll_line_index_" + bookName;
        return prefs.getInt(key, -1);
    }
    
    /**
     * 清除指定书籍的滚动位置（包括数据块索引和行索引）
     */
    public void clearScrollPosition(String bookName) {
        if (bookName == null || bookName.isEmpty()) {
            return;
        }
        String keyPosition = "scroll_position_" + bookName;
        String keyChunkIndex = "scroll_chunk_index_" + bookName;
        String keyLineIndex = "scroll_line_index_" + bookName;
        prefs.edit()
                .remove(keyPosition)
                .remove(keyChunkIndex)
                .remove(keyLineIndex)
                .apply();
    }
}

