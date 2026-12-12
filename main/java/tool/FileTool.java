package tool;

import android.util.Log;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

public class FileTool {
    public static File file=null;
    public static boolean delFolder(File dir) {
        if (!dir.exists()) {
            Log.d("FileDelete", "目录不存在: " + dir.getAbsolutePath());
            return false;
        }
        return deleteDirectoryInternal(dir, 0, new HashSet<>());
    }

    private static boolean deleteDirectoryInternal(File dir, int depth, Set<String> visited) {
        int MAX_DEPTH = 100;
        // 终止条件 1：深度超限
        if (depth > MAX_DEPTH) {
            Log.e("FileDelete", "递归深度超限 (" + MAX_DEPTH + ")，可能存在循环引用: " + dir.getAbsolutePath());
            return false;
        }

        // 终止条件 2：检测循环引用
        try {
            String canonical = dir.getCanonicalPath();
            if (visited.contains(canonical)) {
                Log.w("FileDelete", "检测到循环引用，跳过: " + canonical);
                return true; // 跳过循环部分
            }
            visited.add(canonical);
        } catch (IOException e) {
            Log.e("FileDelete", "获取规范路径失败: " + e.getMessage());
            // 继续执行，但风险增加
        }

        // 如果是目录，递归删除子项
        if (dir.isDirectory()) {
            File[] children = dir.listFiles();
            if (children != null) {
                for (File child : children) {
                    // 跳过指向自身的链接
                    try {
                        if (child.getCanonicalPath().equals(dir.getCanonicalPath())) {
                            Log.w("FileDelete", "跳过指向自身的链接: " + child.getAbsolutePath());
                            continue;
                        }
                    } catch (IOException e) {
                        // 忽略
                    }

                    boolean success = deleteDirectoryInternal(child, depth + 1, visited);
                    if (!success) {
                        Log.e("FileDelete", "删除子项失败: " + child.getAbsolutePath());
                        return false;
                    }
                }
            }
        }

        // 最后删除自身
        boolean deleted = dir.delete();
        if (!deleted) {
            Log.e("FileDelete", "删除失败: " + dir.getAbsolutePath());
        }
        return deleted;
    }
    /**
     * 在 path 下按“文件名以 front 开头且以 behind 结尾”取最新修改的一个文件。
     * front / behind 传空串表示不限制该侧。
     */
    public static File findFiles(File path,String front,String behind) throws IOException {
        File[] files = path.listFiles();
        if (files==null||files.length==0) {
            throw new IOException("zip目录不存在、不是目录、或无权限访问");
        }
        Log.d("findFile", Arrays.toString(files));
        Arrays.sort(files, (a, b) -> Long.compare(b.lastModified(), a.lastModified()));
        for (File f : files) {
            boolean nameSuit = f.getName().startsWith(front) && f.getName().endsWith(behind);
            if (f.isFile()&&nameSuit) {
                Log.d("findFile",f.getPath());
                return f;
            }
        }
        throw new IOException("文件出错了不存在");
    }
    public static boolean delFile(File dir){
        //return file.exists() && file.isFile() && file.delete();
        Log.d("FileDelete", "========== 开始删除文件 ==========");
        // 检查点 2：文件路径是否存在
        String path = dir.getAbsolutePath();
        Log.d("FileDelete", "文件路径: " + path);
        // 检查点 3：文件是否存在
        if (!dir.exists()) {
            Log.e("FileDelete", "❌ 文件不存在: " + path);
            return false;
        }
        // 检查点 4：是否是一个文件（而不是文件夹）
        if (!dir.isFile()) {
            Log.e("FileDelete", "❌ 路径指向的是一个目录，而不是文件: " + path);
            return false;
        }
        // 检查点 5：是否可读
        if (!dir.canRead()) {
            Log.e("FileDelete", "❌ 文件不可读: " + path);
        }
        // 检查点 6：是否可写（删除本质上需要写入权限）
        if (!dir.canWrite()) {
            Log.e("FileDelete", "❌ 文件不可写（可能没有删除权限）: " + path);
        }
        // 检查点 7：文件大小（空文件也可能删除失败）
        long size = dir.length();
        Log.d("FileDelete", "文件大小: " + size + " 字节");
        // 检查点 8：尝试删除
        boolean deleted = dir.delete();
        if (deleted) {
            Log.d("FileDelete", "✅ 文件删除成功: " + path);
        } else {
            Log.e("FileDelete", "❌ 文件删除失败，原因未知");
            // 补充检查：文件是否被占用
            //checkIfFileLocked(file);
        }
        Log.d("FileDelete", "========== 删除结束 ==========");
        return deleted;
    }
    public static String readFile(String relativePath) {
        File dir = new File(file, relativePath);
        if (!dir.exists() || !dir.isFile()) {
            return null;
        }
        try (FileInputStream fis = new FileInputStream(dir)) {
            byte[] data = new byte[(int) dir.length()];
            int bytesRead = fis.read(data);
            return new String((bytesRead == data.length) ? data : null, StandardCharsets.UTF_8);
        } catch (IOException e) {
            Log.d("File","Error"+e);
            return null;
        }
    }
    public static boolean writeFile(String relativePath, byte[] data, boolean append) {
        if (data == null || data.length == 0) {
            return false;
        }
        try {
            // 1. 构造文件对象
            File dir = new File(file, relativePath);
            // 2. 确保父目录存在（关键步骤！）
            File parentDir = dir.getParentFile();
            if (parentDir != null && !parentDir.exists()) {
                if (!parentDir.mkdirs()) {
                    // 如果父目录创建失败，直接返回
                    return false;
                }
            }
            // 3. 写入数据
            try (FileOutputStream fos = new FileOutputStream(dir, append)) {
                fos.write(data);
                fos.flush();
                return true;
            }
        } catch (IOException e) {
            Log.d("File","Error"+e);
            return false;
        }
    }
    public static boolean createFolder(File folder) {
        // 如果文件夹已存在且是目录，直接返回成功
        if (folder.exists() && folder.isDirectory()) {
            return true;
        }
        // 关键：使用 mkdirs()（带 s）创建目录，包括任何必需但不存在的父目录
        return folder.mkdirs();
    }
}
