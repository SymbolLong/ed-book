package com.edbook.scroll.view;

/**
 * 滚动调试配置
 * 统一管理所有滚动策略的调试开关
 */
public class ScrollDebugConfig {
    /**
     * 是否绘制调试框架（垂直方向）
     * 控制垂直滚动策略类的框架绘制
     */
    public static final boolean DEBUG_DRAW_FRAMES_VERTICAL = false;
    
    /**
     * 是否绘制调试框架（水平方向）
     * 控制水平滚动策略类的框架绘制
     */
    public static final boolean DEBUG_DRAW_FRAMES_HORIZONTAL = true;
    
    /**
     * 是否绘制调试框架（向后兼容，默认使用垂直方向的设置）
     */
    @Deprecated
    public static final boolean DEBUG_DRAW_FRAMES = DEBUG_DRAW_FRAMES_VERTICAL;
}

