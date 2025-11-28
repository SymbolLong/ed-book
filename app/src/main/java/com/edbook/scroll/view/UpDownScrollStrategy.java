package com.edbook.scroll.view;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;

import java.util.List;

/**
 * 从上往下滚动策略
 * 独立实现，防止修改其他滚动方向时引起级联问题
 */
public class UpDownScrollStrategy {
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
     * 绘制从上往下的滚动
     * 
     * @param canvas 画布
     * @param width 屏幕宽度
     * @param height 屏幕高度
     * @param scrollPosition 滚动位置（从0开始，表示第一行的滚动偏移）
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
            return;
        }
        
        float lineHeight = fontSize * 1.5f;
        float topY = 0f; // 顶部位置（第一行从屏幕顶部开始）
        
        // 绘制屏幕边界框架（已关闭垂直方向的调试绘制）
        if (ScrollDebugConfig.DEBUG_DRAW_FRAMES_VERTICAL && debugPaint != null) {
            // 屏幕边界（红色）
            debugPaint.setColor(Color.RED);
            canvas.drawRect(0, 0, width, height, debugPaint);
            
            // 顶部线（绿色）
            debugPaint.setColor(Color.GREEN);
            canvas.drawLine(0, fontSize, width, fontSize, debugPaint);
            
            // 绘制坐标信息
            Paint debugTextPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            debugTextPaint.setTextSize(20f);
            debugTextPaint.setColor(Color.WHITE);
            canvas.drawText(String.format("scrollPos=%.1f", scrollPosition), 10, 30, debugTextPaint);
            canvas.drawText(String.format("height=%d", height), 10, 55, debugTextPaint);
            canvas.drawText(String.format("topY=%.1f", topY), 10, 80, debugTextPaint);
        }
        
        // 从上往下：逐行从顶部进入，连续滚动
        // scrollPosition 表示第一行的滚动偏移（从0开始，向下滚动时增加）
        // 第i行的y坐标 = topY + scrollPosition - i * lineHeight
        // 当 scrollPosition >= i * lineHeight 时，第i行从顶部进入
        
        // 计算可见行的范围，优化性能
        // 第i行的y坐标 = topY + scrollPosition - i * lineHeight = scrollPosition - i * lineHeight
        // 要使第i行可见，需要：0 <= y <= height
        // 即：0 <= scrollPosition - i * lineHeight <= height
        // 即：(scrollPosition - height) / lineHeight <= i <= scrollPosition / lineHeight
        // 同时，第i行必须已经开始显示：scrollPosition >= i * lineHeight
        
        // 计算可能可见的行范围（扩大范围以确保不遗漏）
        // 当 scrollPosition = 0 时，第一行应该显示，所以 startLine 应该至少包含 0
        int startLine = Math.max(0, (int)Math.floor((scrollPosition - height) / lineHeight) - 1);
        int endLine = Math.min(cachedLines.size(), (int)Math.ceil((scrollPosition + height) / lineHeight) + 2);
        
        // 确保至少检查第一行（当 scrollPosition = 0 时）
        if (scrollPosition == 0 && cachedLines.size() > 0) {
            startLine = 0;
            endLine = Math.max(endLine, 1);
        }
        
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
            
            // 计算第i行的y坐标（文本基线位置，drawTextLine 会加上 fontSize）
            // 当 scrollPosition = 0, i = 0 时：y = 0 + 0 - 0 = 0
            // 文本会绘制在 y + fontSize 的位置，即 fontSize，这是正确的（第一行在顶部）
            float y = topY + scrollPosition - lineStartOffset;
            
            // 只绘制可见区域内的行（y在屏幕范围内，或者部分可见）
            // 注意：y 是传递给 drawTextLine 的参数，drawTextLine 内部会加上 fontSize
            // 所以实际文本显示位置 = y + fontSize
            // 第一行应该在屏幕顶部，所以 y = 0 时，文本显示在 fontSize 位置，这是对的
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
        // 从上往下：连续滚动，多行同时从顶部进入
        return scrollPosition + delta;
    }
    
    /**
     * 重置滚动位置
     * 
     * @return 初始滚动位置
     */
    public static float resetScrollPosition() {
        // 第一行从屏幕顶端开始，scrollPosition从0开始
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

