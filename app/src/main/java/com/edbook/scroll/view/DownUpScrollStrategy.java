package com.edbook.scroll.view;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.util.Log;

import java.util.List;

/**
 * 从下往上滚动策略
 * 独立实现，防止修改其他滚动方向时引起级联问题
 */
public class DownUpScrollStrategy {
    private static final String TAG = "DownUpScrollStrategy";
    
    // 调试画笔
    private static Paint debugPaint;
    
    static {
        if (ScrollDebugConfig.DEBUG_DRAW_FRAMES_VERTICAL) {
            debugPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            debugPaint.setStyle(Paint.Style.STROKE);
            debugPaint.setStrokeWidth(2f);
        }
    }
    
    /**
     * 绘制从下往上的滚动
     * 
     * @param canvas 画布
     * @param width 屏幕宽度
     * @param height 屏幕高度
     * @param scrollPosition 滚动位置（从0开始，向上滚动时增加）
     * @param fontSize 字体大小
     * @param cachedLines 缓存的分行结果
     * @param lineCharIndexOffsets 每行的字符索引偏移
     * @param textPaint 文本画笔
     * @param drawTextLineCallback 绘制文本行的回调函数
     */
    public static void draw(
            Canvas canvas,
            int width,
            int height,
            float scrollPosition,
            float fontSize,
            List<String> cachedLines,
            int[] lineCharIndexOffsets,
            Paint textPaint,
            DrawTextLineCallback drawTextLineCallback) {
        
        if (cachedLines == null || cachedLines.isEmpty()) {
            Log.d(TAG, "draw: cachedLines为空，不绘制");
            return;
        }
        
        float lineHeight = fontSize * 1.5f;
        // 底部位置：第一行应该在屏幕底部可见
        // drawTextLine 内部会加上 fontSize，所以如果想让基线在 height - fontSize，需要传递 height - 2*fontSize
        // 但这样会让文本显示在 height - fontSize 到 height 之间，这是正确的
        float bottomY = height - 2 * fontSize; // 底部位置（考虑 drawTextLine 会加上 fontSize）
        
        // 绘制屏幕边界框架（已关闭垂直方向的调试绘制）
        if (ScrollDebugConfig.DEBUG_DRAW_FRAMES_VERTICAL && debugPaint != null) {
            // 屏幕边界（红色）
            debugPaint.setColor(Color.RED);
            canvas.drawRect(0, 0, width, height, debugPaint);
            
            // 顶部线（绿色）
            debugPaint.setColor(Color.GREEN);
            canvas.drawLine(0, fontSize, width, fontSize, debugPaint);
            
            // 底部线（蓝色）
            debugPaint.setColor(Color.BLUE);
            canvas.drawLine(0, bottomY, width, bottomY, debugPaint);
            canvas.drawLine(0, bottomY + lineHeight, width, bottomY + lineHeight, debugPaint);
            
            // 绘制坐标信息
            Paint debugTextPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            debugTextPaint.setTextSize(20f);
            debugTextPaint.setColor(Color.WHITE);
            canvas.drawText(String.format("scrollPos=%.1f", scrollPosition), 10, 30, debugTextPaint);
            canvas.drawText(String.format("height=%d", height), 10, 55, debugTextPaint);
            canvas.drawText(String.format("bottomY=%.1f", bottomY), 10, 80, debugTextPaint);
        }
        
        // 从下往上：逐行从底部进入，连续滚动
        // scrollPosition 表示第一行的滚动偏移（从0开始，向上滚动时增加）
        // 第i行的y坐标 = bottomY - scrollPosition + i * lineHeight = height - scrollPosition + i * lineHeight
        // 当 scrollPosition >= i * lineHeight 时，第i行从底部进入
        
        // 计算可见行的范围，优化性能
        // 第i行的y坐标 = height - scrollPosition + i * lineHeight
        // 要使第i行可见，需要：0 <= y <= height
        // 即：0 <= height - scrollPosition + i * lineHeight <= height
        // 即：scrollPosition - height <= i * lineHeight <= scrollPosition
        // 即：(scrollPosition - height) / lineHeight <= i <= scrollPosition / lineHeight
        
        // 计算可能可见的行范围（扩大范围以确保不遗漏）
        // 当 scrollPosition = 0 时，第一行应该显示，所以 startLine 应该至少包含 0
        int startLine = Math.max(0, (int)Math.floor((scrollPosition - height) / lineHeight) - 1);
        int endLine = Math.min(cachedLines.size(), (int)Math.ceil((scrollPosition + height) / lineHeight) + 2);
        
        // 确保至少检查第一行（当 scrollPosition = 0 时）
        if (scrollPosition == 0 && cachedLines.size() > 0) {
            startLine = 0;
            endLine = Math.max(endLine, 1);
        }
        
        int drawnLines = 0; // 统计实际绘制的行数
        
        // 遍历所有可能可见的行
        for (int i = startLine; i < endLine; i++) {
            if (i >= cachedLines.size()) {
                break;
            }
            
            // 计算第i行应该从什么时候开始显示
            float lineStartOffset = i * lineHeight;
            
            // 如果当前滚动位置还没到这个行的起始位置，跳过
            if (scrollPosition < lineStartOffset) {
                continue;
            }
            
            // 计算第i行的y坐标（传递给 drawTextLine 的参数）
            // 从下往上：第一行从屏幕底部开始，向上滚动
            // 当 scrollPosition = 0, i = 0 时：y = (height - 2*fontSize) - 0 + 0 = height - 2*fontSize
            // drawTextLine 内部会加上 fontSize，所以实际绘制位置 = (height - 2*fontSize) + fontSize = height - fontSize
            // drawText 的 y 是基线位置，文本会显示在基线到基线+fontSize之间
            // 所以文本会显示在 height - fontSize 到 height 之间，这是正确的（在屏幕底部可见）
            float y = bottomY - scrollPosition + lineStartOffset;
            
            // 只绘制可见区域内的行（y在屏幕范围内，或者部分可见）
            // 注意：y 是传递给 drawTextLine 的参数，drawTextLine 内部会加上 fontSize
            // 所以实际文本显示位置 = y + fontSize
            // 第一行应该在屏幕底部，所以当 scrollPosition = 0, i = 0 时：
            // y = height - 2*fontSize，文本基线在 height - fontSize，文本内容在 height - fontSize 到 height 之间
            if (y >= -lineHeight && y <= height + lineHeight) {
                String line = cachedLines.get(i);
                if (line == null || line.isEmpty()) {
                    continue;
                }
                
                float lineWidth = textPaint.measureText(line);
                float x = (width - lineWidth) / 2f; // 居中
                
                // 获取字符索引
                int charIndex = 0;
                if (lineCharIndexOffsets != null && i >= 0 && i < lineCharIndexOffsets.length) {
                    charIndex = lineCharIndexOffsets[i];
                }
                
                // 绘制行框架（调试用，已关闭）
                if (ScrollDebugConfig.DEBUG_DRAW_FRAMES_VERTICAL && debugPaint != null) {
                    // 行的边界框（黄色）
                    debugPaint.setColor(Color.YELLOW);
                    canvas.drawRect(x, y, x + lineWidth, y + lineHeight, debugPaint);
                    
                    // 行的中心线（青色）
                    debugPaint.setColor(Color.CYAN);
                    float centerY = y + fontSize;
                    canvas.drawLine(x, centerY, x + lineWidth, centerY, debugPaint);
                    
                    // 行号标签
                    Paint labelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
                    labelPaint.setTextSize(16f);
                    labelPaint.setColor(Color.MAGENTA);
                    canvas.drawText(String.format("L%d", i), x + 5, y + 20, labelPaint);
                }
                
                // 调用回调函数绘制文本行
                // y 是文本基线的位置，drawTextLine 内部会加上 fontSize
                drawTextLineCallback.drawTextLine(canvas, line, x, y, charIndex);
                drawnLines++;
            }
        }
    }
    
    /**
     * 更新滚动位置
     * 
     * @param scrollPosition 当前滚动位置
     * @param delta 滚动增量
     * @return 新的滚动位置
     */
    public static float updateScrollPosition(float scrollPosition, float delta) {
        // 从下往上：连续滚动，多行同时从底部进入
        // scrollPosition 增加时，行向上移动
        float newPosition = scrollPosition + delta;
        Log.d(TAG, String.format("updateScrollPosition: scrollPosition=%.2f, delta=%.2f, newPosition=%.2f",
                scrollPosition, delta, newPosition));
        return newPosition;
    }
    
    /**
     * 重置滚动位置
     * 
     * @return 初始滚动位置
     */
    public static float resetScrollPosition() {
        // 第一行从屏幕顶端开始，scrollPosition从0开始
        Log.d(TAG, "resetScrollPosition: 重置为0");
        return 0f;
    }
    
    /**
     * 绘制文本行的回调接口
     */
    public interface DrawTextLineCallback {
        /**
         * 绘制文本行
         * 
         * @param canvas 画布
         * @param line 文本行
         * @param x x坐标
         * @param y y坐标
         * @param charIndex 起始字符索引
         */
        void drawTextLine(Canvas canvas, String line, float x, float y, int charIndex);
    }
}

