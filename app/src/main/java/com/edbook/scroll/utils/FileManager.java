package com.edbook.scroll.utils;

import android.content.Context;
import android.content.res.AssetManager;
import android.os.Environment;
import android.util.Log;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * 文件管理工具类
 * 处理大文本文件的读取和拆分
 */
public class FileManager {
    private static final String TAG = "FileManager";
    private static final String BOOKS_DIR = "books";
    private static final String CHUNKS_DIR = "chunks";
    private static final int CHUNK_SIZE = 50000; // 每个分块约5万字符
    private static final int MAX_LOAD_CHARS = 500000; // 最大加载字符数（约50万字符，避免OOM）
    
    /**
     * 获取books目录
     */
    public static File getBooksDir(Context context) {
        File booksDir = new File(context.getFilesDir(), BOOKS_DIR);
        if (!booksDir.exists()) {
            booksDir.mkdirs();
        }
        return booksDir;
    }
    
    /**
     * 获取chunks目录
     */
    public static File getChunksDir(Context context) {
        File chunksDir = new File(context.getFilesDir(), CHUNKS_DIR);
        if (!chunksDir.exists()) {
            chunksDir.mkdirs();
        }
        return chunksDir;
    }
    
    /**
     * 获取所有书籍文件列表
     */
    public static List<String> getBookList(Context context) {
        List<String> bookList = new ArrayList<>();
        File booksDir = getBooksDir(context);
        File[] files = booksDir.listFiles();
        if (files != null) {
            for (File file : files) {
                if (file.isFile() && file.getName().endsWith(".txt")) {
                    bookList.add(file.getName());
                }
            }
        }
        return bookList;
    }
    
    /**
     * 读取文本文件内容（优化大文件处理）
     * 限制最大加载字符数，避免OOM
     */
    public static String readTextFile(Context context, String fileName) {
        return readTextFile(context, fileName, MAX_LOAD_CHARS);
    }
    
    /**
     * 读取文本文件内容（优化：限制最大字符数）
     */
    public static String readTextFile(Context context, String fileName, int maxChars) {
        File file = new File(getBooksDir(context), fileName);
        if (!file.exists() || file.length() == 0) {
            return "";
        }
        
        StringBuilder content = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(new FileInputStream(file), StandardCharsets.UTF_8))) {
            String line;
            int charCount = 0;
            while ((line = reader.readLine()) != null) {
                int lineLength = line.length() + 1; // +1 for newline
                
                // 优化：限制加载的字符数，避免OOM
                if (charCount + lineLength > maxChars) {
                    int remaining = maxChars - charCount;
                    if (remaining > 0) {
                        content.append(line, 0, Math.min(remaining, line.length()));
                        if (remaining < line.length()) {
                            content.append("\n");
                        }
                    }
                    Log.d(TAG, "文件过大，只加载前 " + maxChars + " 个字符");
                    break;
                }
                
                content.append(line).append("\n");
                charCount += lineLength;
            }
        } catch (IOException e) {
            Log.e(TAG, "读取文件失败: " + fileName, e);
            return "";
        }
        
        return content.toString();
    }
    
    /**
     * 将大文件拆分成多个子文件
     * 优化：使用流式处理，避免一次性加载整个文件到内存
     */
    public static List<String> splitFile(Context context, String fileName) {
        File sourceFile = new File(getBooksDir(context), fileName);
        if (!sourceFile.exists()) {
            return new ArrayList<>();
        }
        
        // 清理旧的chunks
        clearChunks(context, fileName);
        
        // 优化：使用流式处理，避免内存占用翻倍
        return splitFileStreaming(context, fileName, sourceFile);
    }
    
    /**
     * 流式拆分文件（优化：避免一次性加载整个文件）
     */
    private static List<String> splitFileStreaming(Context context, String fileName, File sourceFile) {
        List<String> chunkFiles = new ArrayList<>();
        
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(new FileInputStream(sourceFile), StandardCharsets.UTF_8))) {
            
            StringBuilder currentChunk = new StringBuilder();
            int chunkIndex = 0;
            int currentSize = 0;
            
            String line;
            while ((line = reader.readLine()) != null) {
                int lineSize = line.length() + 1; // +1 for newline
                
                // 如果当前分块加上新行会超过大小，先写入当前分块
                if (currentSize + lineSize > CHUNK_SIZE && currentChunk.length() > 0) {
                    String chunkFileName = getChunkFileName(fileName, chunkIndex);
                    File chunkFile = new File(getChunksDir(context), chunkFileName);
                    
                    try (FileOutputStream fos = new FileOutputStream(chunkFile)) {
                        fos.write(currentChunk.toString().getBytes(StandardCharsets.UTF_8));
                    }
                    chunkFiles.add(chunkFileName);
                    chunkIndex++;
                    currentChunk = new StringBuilder();
                    currentSize = 0;
                }
                
                currentChunk.append(line).append("\n");
                currentSize += lineSize;
            }
            
            // 写入最后一个分块
            if (currentChunk.length() > 0) {
                String chunkFileName = getChunkFileName(fileName, chunkIndex);
                File chunkFile = new File(getChunksDir(context), chunkFileName);
                
                try (FileOutputStream fos = new FileOutputStream(chunkFile)) {
                    fos.write(currentChunk.toString().getBytes(StandardCharsets.UTF_8));
                }
                chunkFiles.add(chunkFileName);
            }
            
        } catch (IOException e) {
            Log.e(TAG, "流式拆分文件失败: " + fileName, e);
        }
        
        Log.d(TAG, "文件 " + fileName + " 拆分为 " + chunkFiles.size() + " 个分块（流式处理）");
        return chunkFiles;
    }
    
    /**
     * 读取分块文件
     */
    public static String readChunkFile(Context context, String chunkFileName) {
        File file = new File(getChunksDir(context), chunkFileName);
        if (!file.exists()) {
            return "";
        }
        
        StringBuilder content = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(new FileInputStream(file), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                content.append(line).append("\n");
            }
        } catch (IOException e) {
            Log.e(TAG, "读取分块文件失败: " + chunkFileName, e);
            return "";
        }
        
        return content.toString();
    }
    
    /**
     * 获取分块文件名
     */
    private static String getChunkFileName(String originalFileName, int chunkIndex) {
        String baseName = originalFileName.replace(".txt", "");
        return baseName + "_chunk_" + chunkIndex + ".txt";
    }
    
    /**
     * 获取指定书籍的所有分块文件列表（按索引顺序）
     */
    public static List<String> getChunkList(Context context, String fileName) {
        List<String> chunkList = new ArrayList<>();
        File chunksDir = getChunksDir(context);
        String baseName = fileName.replace(".txt", "");
        String prefix = baseName + "_chunk_";
        
        File[] files = chunksDir.listFiles();
        if (files != null) {
            for (File file : files) {
                String name = file.getName();
                if (name.startsWith(prefix) && name.endsWith(".txt")) {
                    chunkList.add(name);
                }
            }
            
            // 按索引排序（chunk_0, chunk_1, chunk_2...）
            chunkList.sort((a, b) -> {
                int indexA = extractChunkIndex(a, prefix);
                int indexB = extractChunkIndex(b, prefix);
                return Integer.compare(indexA, indexB);
            });
        }
        
        return chunkList;
    }
    
    /**
     * 从分块文件名中提取索引
     */
    private static int extractChunkIndex(String chunkFileName, String prefix) {
        try {
            String indexStr = chunkFileName.substring(prefix.length(), chunkFileName.lastIndexOf(".txt"));
            return Integer.parseInt(indexStr);
        } catch (Exception e) {
            return -1;
        }
    }
    
    /**
     * 清理指定书籍的分块文件
     */
    private static void clearChunks(Context context, String fileName) {
        File chunksDir = getChunksDir(context);
        String baseName = fileName.replace(".txt", "");
        File[] files = chunksDir.listFiles();
        if (files != null) {
            for (File file : files) {
                if (file.getName().startsWith(baseName + "_chunk_")) {
                    file.delete();
                }
            }
        }
    }
    
    /**
     * 导入文件到books目录
     */
    public static boolean importFile(Context context, File sourceFile) {
        if (sourceFile == null || !sourceFile.exists() || sourceFile.length() == 0) {
            return false;
        }
        
        // 检查文件大小（20MB限制）
        if (sourceFile.length() > 20 * 1024 * 1024) {
            Log.e(TAG, "文件过大: " + sourceFile.length());
            return false;
        }
        
        File destFile = new File(getBooksDir(context), sourceFile.getName());
        try {
            FileInputStream fis = new FileInputStream(sourceFile);
            FileOutputStream fos = new FileOutputStream(destFile);
            byte[] buffer = new byte[8192];
            int length;
            while ((length = fis.read(buffer)) > 0) {
                fos.write(buffer, 0, length);
            }
            fis.close();
            fos.close();
            return true;
        } catch (IOException e) {
            Log.e(TAG, "导入文件失败", e);
            return false;
        }
    }
    
    /**
     * 从assets目录复制样例文件到books目录
     */
    public static boolean copySampleFileFromAssets(Context context, String assetFileName) {
        AssetManager assetManager = context.getAssets();
        File destFile = new File(getBooksDir(context), assetFileName);
        
        // 如果目标文件已存在，不重复复制
        if (destFile.exists()) {
            return true;
        }
        
        try {
            InputStream is = assetManager.open(assetFileName);
            FileOutputStream fos = new FileOutputStream(destFile);
            byte[] buffer = new byte[8192];
            int length;
            while ((length = is.read(buffer)) > 0) {
                fos.write(buffer, 0, length);
            }
            is.close();
            fos.close();
            Log.d(TAG, "样例文件复制成功: " + assetFileName);
            return true;
        } catch (IOException e) {
            Log.e(TAG, "复制样例文件失败: " + assetFileName, e);
            return false;
        }
    }
    
    /**
     * 初始化样例文件（如果books目录为空，则从assets复制样例文件）
     */
    public static void initSampleFiles(Context context) {
        List<String> bookList = getBookList(context);
        if (bookList.isEmpty()) {
            // 尝试复制样例文件
            copySampleFileFromAssets(context, "庆余年.txt");
        }
    }
}

