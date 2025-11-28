package com.edbook.scroll.view;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.os.Handler;
import android.os.Looper;
import android.util.AttributeSet;
import android.view.View;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * 滚动文本视图
 * 支持上下和下上两个方向的滚动
 * 已优化：缓存分行结果、字符宽度、颜色数组等
 */
public class ScrollTextView extends View {
    private static final int UPDATE_INTERVAL = 16; // 约60fps
    
    private Paint textPaint;
    private Typeface typeface;
    private String text = "";
    private int[] charColorsArray; // 优化：使用int数组代替List<Integer>
    private Random random;
    
    // 滚动参数
    private float scrollSpeed = 50f; // 像素/秒
    private float fontSize = 48f;
    private int scrollDirection = 0; // 0:上下, 1:下上
    
    // 滚动位置
    private float scrollPosition = 0f;
    
    // 逐行滚动相关（用于上下/下上模式）
    private int currentLineIndex = 0; // 当前显示的行索引
    private float currentLineScrollOffset = 0f; // 当前行的滚动偏移
    
    // 数据块加载回调接口
    public interface ChunkLoadCallback {
        /**
         * 当当前数据块即将完成时调用
         * @return true 表示已加载下一个数据块，false 表示没有更多数据块
         */
        boolean onChunkAboutToFinish();
    }
    
    private ChunkLoadCallback chunkLoadCallback; // 数据块加载回调
    
    // 缓存优化
    private List<String> cachedLines; // 缓存的分行结果
    private int[] lineCharIndexOffsets; // 每行的字符索引偏移（缓存）
    private Map<Character, Float> charWidthCache; // 字符宽度缓存
    private boolean needRecalculateLines = true; // 是否需要重新计算分行
    private int cachedWidth = 0; // 缓存的分行时的宽度
    
    private Handler handler;
    private Runnable updateRunnable;
    private boolean isScrolling = false;
    
    public ScrollTextView(Context context) {
        super(context);
        init();
    }
    
    public ScrollTextView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }
    
    private void init() {
        textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        random = new Random();
        handler = new Handler(Looper.getMainLooper());
        charWidthCache = new HashMap<>();
        
        // 设置背景为纯黑色
        setBackgroundColor(Color.BLACK);
        
        // 加载行楷字体
        try {
            typeface = Typeface.createFromAsset(getContext().getAssets(), "xingkai.ttf");
            textPaint.setTypeface(typeface);
        } catch (Exception e) {
            // 如果字体加载失败，使用默认字体
            typeface = Typeface.DEFAULT;
            textPaint.setTypeface(typeface);
        }
        
        updateRunnable = new Runnable() {
            @Override
            public void run() {
                if (isScrolling) {
                    updateScroll();
                    invalidate();
                    handler.postDelayed(this, UPDATE_INTERVAL);
                }
            }
        };
    }
    
    /**
     * 设置文本内容
     */
    public void setText(String text) {
        this.text = text == null ? "" : text;
        generateCharColors();
        needRecalculateLines = true; // 标记需要重新计算分行
        cachedLines = null;
        resetScroll();
        invalidate();
    }
    
    /**
     * 获取文本内容
     */
    public String getText() {
        return text;
    }
    
    /**
     * 为每个字符生成随机颜色（优化：使用int数组）
     */
    private void generateCharColors() {
        int length = text.length();
        charColorsArray = new int[length];
        for (int i = 0; i < length; i++) {
            charColorsArray[i] = generateRandomColor();
        }
    }
    
    /**
     * 生成随机颜色
     * 确保与黑色背景有足够的对比度，避免生成太暗的颜色
     */
    private int generateRandomColor() {
        // 方法1：确保至少有一个RGB分量足够亮（>= 128）
        // 这样可以避免生成太暗的颜色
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
        
        return Color.rgb(r, g, b);
    }
    
    /**
     * 设置滚动速度（像素/秒）
     */
    public void setScrollSpeed(float speed) {
        this.scrollSpeed = speed;
    }
    
    /**
     * 设置字体大小
     */
    public void setFontSize(float size) {
        if (this.fontSize != size) {
            this.fontSize = size;
            textPaint.setTextSize(size);
            charWidthCache.clear(); // 字体大小改变，清除字符宽度缓存
            needRecalculateLines = true; // 需要重新计算分行
            invalidate();
        }
    }
    
    /**
     * 设置滚动方向
     * 0:上下, 1:下上
     */
    public void setScrollDirection(int direction) {
        this.scrollDirection = direction;
        resetScroll();
        invalidate();
    }
    
    /**
     * 重置滚动位置
     * 重要：无论滚动方向如何，文本内容都按从头到尾的顺序显示（1→2→3...）
     * - 上下：新行从屏幕顶部加载，往下滚动（逐行连续滚动）
     * - 下上：新行从屏幕底部加载，往上滚动（逐行连续滚动）
     */
    private void resetScroll() {
        switch (scrollDirection) {
            case 0: // 上下：新行从屏幕顶部加载，往下滚动（逐行连续滚动）
                scrollPosition = UpDownScrollStrategy.resetScrollPosition();
                break;
            case 1: // 下上：新行从屏幕底部加载，往上滚动（逐行连续滚动）
                scrollPosition = DownUpScrollStrategy.resetScrollPosition();
                break;
        }
    }
    
    /**
     * 开始滚动
     */
    public void startScroll() {
        if (!isScrolling) {
            isScrolling = true;
            handler.post(updateRunnable);
        }
    }
    
    /**
     * 停止滚动
     */
    public void stopScroll() {
        isScrolling = false;
        handler.removeCallbacks(updateRunnable);
    }
    
    /**
     * 暂停/继续滚动
     */
    public void togglePause() {
        if (isScrolling) {
            stopScroll();
        } else {
            startScroll();
        }
    }
    
    /**
     * 检查是否正在滚动
     */
    public boolean isScrolling() {
        return isScrolling;
    }
    
    /**
     * 获取当前滚动位置
     */
    public float getScrollPosition() {
        return scrollPosition;
    }
    
    /**
     * 设置滚动位置（用于恢复位置）
     */
    public void setScrollPosition(float position) {
        this.scrollPosition = position;
        invalidate();
    }
    
    /**
     * 获取当前行索引（用于垂直滚动）
     */
    public int getCurrentLineIndex() {
        return currentLineIndex;
    }
    
    /**
     * 设置当前行索引（用于恢复位置）
     */
    public void setCurrentLineIndex(int lineIndex) {
        this.currentLineIndex = lineIndex;
    }
    
    /**
     * 设置数据块加载回调
     */
    public void setChunkLoadCallback(ChunkLoadCallback callback) {
        this.chunkLoadCallback = callback;
    }
    
    /**
     * 更新滚动位置
     */
    private void updateScroll() {
        float delta = scrollSpeed * UPDATE_INTERVAL / 1000f;
        
        switch (scrollDirection) {
            case 0: // 上下：逐行滚动，每行从顶部进入
            case 1: // 下上：逐行滚动，每行从底部进入
                updateVerticalScroll(delta);
                break;
        }
    }
    
    /**
     * 更新垂直滚动（连续滚动逻辑：多行同时滚动）
     */
    private void updateVerticalScroll(float delta) {
        if (cachedLines == null || cachedLines.isEmpty()) {
            return;
        }
        
        int height = getHeight();
        if (height <= 0) {
            return;
        }
        
        if (scrollDirection == 0) {
            // 上下：使用独立的滚动策略
            scrollPosition = UpDownScrollStrategy.updateScrollPosition(scrollPosition, delta);
        } else {
            // 下上：使用独立的滚动策略
            scrollPosition = DownUpScrollStrategy.updateScrollPosition(scrollPosition, delta);
        }
    }
    
    /**
     * 获取字符宽度（优化：使用缓存）
     */
    private float getCharWidth(char c) {
        Float width = charWidthCache.get(c);
        if (width == null) {
            width = textPaint.measureText(String.valueOf(c));
            charWidthCache.put(c, width);
        }
        return width;
    }
    
    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        
        if (text.isEmpty()) {
            return;
        }
        
        int width = getWidth();
        int height = getHeight();
        
        textPaint.setTextSize(fontSize);
        
        switch (scrollDirection) {
            case 0: // 上下
            case 1: // 下上
                drawVerticalScroll(canvas, width, height);
                break;
        }
    }
    
    /**
     * 绘制垂直滚动（上下/下上）
     * 逐行连续滚动：每行从顶部/底部进入，当上一行滚动一个行高后，下一行进入
     */
    private void drawVerticalScroll(Canvas canvas, int width, int height) {
        if (width <= 0 || height <= 0) {
            return;
        }
        
        // 如果宽度改变或需要重新计算，则重新计算分行
        if (needRecalculateLines || cachedLines == null || cachedWidth != width) {
            calculateLines(width);
            cachedWidth = width;
            needRecalculateLines = false;
        }
        
        if (cachedLines == null || cachedLines.isEmpty()) {
            android.util.Log.w("ScrollTextView", "drawVerticalScroll: cachedLines 为空或空列表");
            return;
        }
        
        float lineHeight = fontSize * 1.5f;
        
        if (scrollDirection == 0) {
            // 上下：使用独立的滚动策略
            UpDownScrollStrategy.draw(
                canvas,
                width,
                height,
                scrollPosition,
                fontSize,
                cachedLines,
                lineCharIndexOffsets,
                textPaint,
                (c, line, x, y, charIndex) -> drawTextLine(c, line, x, y, charIndex)
            );
        } else {
            // 下上：使用独立的滚动策略
            DownUpScrollStrategy.draw(
                canvas,
                width,
                height,
                scrollPosition,
                fontSize,
                cachedLines,
                lineCharIndexOffsets,
                textPaint,
                (c, line, x, y, charIndex) -> drawTextLine(c, line, x, y, charIndex)
            );
        }
    }
    
    /**
     * 预计算分行（优化：只在需要时计算一次）
     */
    private void calculateLines(int width) {
        cachedLines = new ArrayList<>();
        float padding = fontSize;
        float maxLineWidth = width - 2 * padding;
        
        StringBuilder currentLine = new StringBuilder();
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            
            if (c == '\n') {
                if (currentLine.length() > 0) {
                    cachedLines.add(currentLine.toString());
                    currentLine = new StringBuilder();
                } else {
                    cachedLines.add("");
                }
                continue;
            }
            
            if (c == '\r') {
                continue;
            }
            
            // 优化：使用缓存的字符宽度
            float charWidth = getCharWidth(c);
            
            // 检查是否需要换行
            if (currentLine.length() > 0) {
                float currentLineWidth = textPaint.measureText(currentLine.toString());
                if (currentLineWidth + charWidth > maxLineWidth) {
                    cachedLines.add(currentLine.toString());
                    currentLine = new StringBuilder();
                }
            }
            
            currentLine.append(c);
        }
        
        if (currentLine.length() > 0) {
            cachedLines.add(currentLine.toString());
        }
        
        // 预计算每行的字符索引偏移
        calculateLineCharIndexOffsets();
    }
    
    /**
     * 计算并缓存每行的字符索引偏移
     */
    private void calculateLineCharIndexOffsets() {
        if (cachedLines == null) {
            return;
        }
        
        lineCharIndexOffsets = new int[cachedLines.size()];
        int index = 0;
        for (int i = 0; i < cachedLines.size(); i++) {
            lineCharIndexOffsets[i] = index;
            index += cachedLines.get(i).length();
            if (i < cachedLines.size() - 1) {
                index++; // 换行符
            }
        }
    }
    
    /**
     * 获取指定行的起始字符索引（优化：使用缓存）
     */
    private int getCachedCharIndex(int lineIndex) {
        if (lineCharIndexOffsets != null && lineIndex >= 0 && lineIndex < lineCharIndexOffsets.length) {
            return lineCharIndexOffsets[lineIndex];
        }
        return 0;
    }
    
    /**
     * 绘制文本行（每个字随机颜色）
     * 优化：使用缓存的字符宽度
     * 重要：确保按原始顺序绘制字符（从左到右：A->B->C->D...）
     */
    private void drawTextLine(Canvas canvas, String line, float x, float y, int startCharIndex) {
        if (line == null || line.isEmpty()) {
            return;
        }
        
        if (charColorsArray == null || charColorsArray.length == 0) {
            // 如果没有颜色数组，生成一个
            generateCharColors();
        }
        
        float charX = x;
        // 按顺序绘制每个字符（从左到右）
        for (int i = 0; i < line.length(); i++) {
            // charIndex 是字符在原始文本中的索引（从0开始，按顺序：0,1,2,3...）
            int charIndex = startCharIndex + i;
            
            // 设置字符颜色
            if (charIndex >= 0 && charIndex < charColorsArray.length) {
                textPaint.setColor(charColorsArray[charIndex]);
            } else {
                textPaint.setColor(generateRandomColor());
            }
            
            // 获取当前字符（按顺序：line[0], line[1], line[2]...）
            char c = line.charAt(i);
            String charStr = String.valueOf(c);
            float charWidth = getCharWidth(c); // 使用缓存的字符宽度
            
            // 绘制字符（y坐标需要加上字体大小，因为drawText的y是基线位置）
            canvas.drawText(charStr, charX, y + fontSize, textPaint);
            charX += charWidth;
        }
    }
    
    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        stopScroll();
    }
}
