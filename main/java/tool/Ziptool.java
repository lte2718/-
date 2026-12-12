package tool;

import android.annotation.SuppressLint;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.Settings;
import android.util.Log;
import net.lingala.zip4j.ZipFile;
import net.lingala.zip4j.exception.ZipException;
import net.lingala.zip4j.model.FileHeader;
import net.lingala.zip4j.model.ZipParameters;
import net.lingala.zip4j.model.enums.AesKeyStrength;
import net.lingala.zip4j.model.enums.CompressionLevel;
import net.lingala.zip4j.model.enums.CompressionMethod;
import net.lingala.zip4j.model.enums.EncryptionMethod;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
public class Ziptool {
    public static String zipPath="/storage/emulated/0/.pr/";

    /**
     * 解压缓存目录。懒加载：进程被系统重建后若直接从 keyStoreActivity 恢复，
     * FileTool.file 还是 null，静态初始化会抛 ExceptionInInitializerError。
     */
    public static String cachePath() {
        if (FileTool.file == null) {
            throw new IllegalStateException("FileTool.file 尚未初始化");
        }
        return new File(FileTool.file, "unzipped").getPath();
    }

    /** 密码相关失败（未提供密码 / 密码错误），调用方可据此提示用户重新输入 */
    public static class PasswordException extends IOException {
        public PasswordException(String message) { super(message); }
        public PasswordException(String message, Throwable cause) { super(message, cause); }
    }

    /**
     * 密码库默认存放目录：<FileTool.file>/files/user/<用户名>。
     * 每个用户一个目录，天然隔离，不会再选到别人的包。
     */
    public static File vaultDir(String userName) {
        if (FileTool.file == null) {
            throw new IllegalStateException("FileTool.file 尚未初始化");
        }
        return new File(FileTool.file, "files/user/" + userName);
    }

    /** 本次会话实际读到的密码库压缩包；null 表示还没定位过 */
    private static File vaultFile = null;
    /** 保存时是否同时把改动同步回 .pr/ 里的旧包 */
    public static boolean syncLegacy = false;

    /**
     * 定位当前用户的密码库压缩包：优先默认目录，找不到再退回旧的 zipPath。
     * 两边都没有时抛出 IOException。
     */
    public static File findVault(String userName) throws IOException {
        File found;
        try {
            found = FileTool.findFiles(vaultDir(userName), "#", "");
        } catch (IOException | IllegalStateException ignored) {
            // 默认目录不存在或里面没有包，继续尝试旧位置
            found = FileTool.findFiles(new File(zipPath), "#", "");
        }
        vaultFile = found;
        return found;
    }

    /** 本次会话的密码库是否来自旧位置 .pr/（只有这种情况才有“旧包”可同步） */
    public static boolean vaultFromLegacy() {
        File parent = vaultFile == null ? null : vaultFile.getParentFile();
        return parent != null && parent.getPath().equals(new File(zipPath).getPath());
    }

    /**
     * 两个位置都没有密码库时，在缓存里放一个空文件，当作空密码库起步。
     * 不写任何内容：用户没添加东西就退出时 dirty 仍为 false，不会生成空包。
     */
    public static void createEmptyVault() throws IOException {
        File dir = new File(cachePath());
        if (!dir.exists() && !dir.mkdirs()) {
            throw new IOException("无法创建缓存目录: " + dir.getPath());
        }
        File txt = new File(dir, "passwords.txt");
        if (!txt.exists() && !txt.createNewFile()) {
            throw new IOException("无法创建密码文件: " + txt.getPath());
        }
    }
    // 创建匹配器，匹配当前目录下所有 .zip 文件
    @SuppressLint("NewApi")
    public static void CheckPermission(Context context){
        // MANAGE_EXTERNAL_STORAGE 是 API 30 才有的，低版本直接跳过，避免 NoSuchMethodError
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && !Environment.isExternalStorageManager()) {
          try {
                Intent intent = new Intent(
                        Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                        Uri.parse("package:" +context.getPackageName())
                );
                context.startActivity(intent);
          } catch (ActivityNotFoundException e) {
              Intent fallback = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
              fallback.setData(Uri.parse("package:" +context.getPackageName()));
              context.startActivity(fallback);
          }
        }
    }
    public static void unzip(File file, String password) throws IOException {
        if (file == null || !file.isFile()) {
            throw new IOException("压缩包不存在: " + (file == null ? "null" : file.getPath()));
        }
        boolean hasPassword = password != null && !password.isEmpty();
        ZipFile zipFile = null;
        try {
            zipFile = hasPassword ? new ZipFile(file, password.toCharArray()) : new ZipFile(file);

            if (!zipFile.isValidZipFile()) {
                throw new IOException("不是有效的 zip 文件: " + file.getName());
            }
            if (zipFile.isEncrypted() && !hasPassword) {
                throw new PasswordException("该压缩包需要密码");
            }
            // 先验密码：密码错误时不会产生任何半成品文件
            verifyPassword(zipFile);

            String target = cachePath();
            File targetDir = new File(target);
            clearQuietly(targetDir);                // 清掉上一次解压的残留
            FileTool.createFolder(targetDir);
            try {
                zipFile.extractAll(target);
            } catch (IOException e) {
                clearQuietly(targetDir);            // 失败不留半成品
                throw toIOException(e);
            }
            flattenIfNested(targetDir);
            Log.d("unZip", "操作已完成" + target);

        } catch (ZipException e) {
            throw toIOException(e);
        } finally {
            // 无论成功失败都要关闭，且要判空、捕获 close 自身的异常
            if (zipFile != null) {
                try {
                    zipFile.close();
                } catch (IOException ignored) {
                    // close 失败不覆盖主异常
                }
            }
        }
    }

    /** 清理目录；目录本来就不存在时静默跳过，避免 delFolder 打出误导性的“目录不存在”日志 */
    private static void clearQuietly(File dir) {
        if (dir.exists()) {
            FileTool.delFolder(dir);
        }
    }

    /**
     * 兼容旧版本打出来的包：那时把 unzipped 目录本身也打进了压缩包，
     * 解压后会变成 unzipped/unzipped/xxx.txt，而读取端只扫一层，就找不到文件了。
     * 这里在目标目录里没有任何文件、却只有一个子目录时，把子目录的内容提上来。
     */
    private static void flattenIfNested(File dir) {
        File[] children = dir.listFiles();
        if (children == null) {
            return;
        }
        File onlyDir = null;
        int dirCount = 0;
        for (File child : children) {
            if (child.isFile()) {
                return;                 // 本来就是平的，不动
            }
            if (child.isDirectory()) {
                dirCount++;
                onlyDir = child;
            }
        }
        if (dirCount != 1) {
            return;
        }
        File[] inner = onlyDir.listFiles();
        if (inner == null) {
            return;
        }
        for (File f : inner) {
            File dest = new File(dir, f.getName());
            if (dest.exists() || !f.renameTo(dest)) {
                return;                 // 提不上去就保持原样，交给上层报错
            }
        }
        //noinspection ResultOfMethodCallIgnored
        onlyDir.delete();
    }

    /**
     * 只读取第一个加密条目的一个字节，解密器初始化时会校验密码，
     * 密码错误在此抛出（type=WRONG_PASSWORD），无需真正解压。
     */
    private static void verifyPassword(ZipFile zipFile) throws IOException {
        List<FileHeader> headers = zipFile.getFileHeaders();
        for (FileHeader header : headers) {
            if (header.isDirectory() || !header.isEncrypted()) {
                continue;
            }
            try (InputStream in = zipFile.getInputStream(header)) {
                in.read(new byte[1]);
                return;
            } catch (ZipException e) {
                throw toIOException(e);
            }
        }
    }

    /** 把 zip4j 的异常翻译成对调用方有意义的 IOException */
    private static IOException toIOException(IOException e) {
        if (e instanceof ZipException
                && ZipException.Type.WRONG_PASSWORD.equals(((ZipException) e).getType())) {
            return new PasswordException("解压密码错误", e);
        }
        if (e instanceof ZipException) {
            return new IOException("解压失败: " + e.getMessage(), e);
        }
        return e;
    }

    public static void zip(String password,Context context,String userName) {
        zipTo(vaultDir(userName), password, context, userName);
    }

    /** 把缓存重新压缩回旧位置 .pr/，用于同步更新旧包 */
    public static void zipLegacy(String password,Context context,String userName) {
        zipTo(new File(zipPath), password, context, userName);
    }

    private static void zipTo(File dir,String password,Context context,String userName) {
        if (userName == null || userName.isEmpty()) {
            throw new RuntimeException("用户名为空，无法保存密码库");
        }
        CheckPermission(context);
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("MM-dd");
        String target = new File(dir, "#"+userName+formatter.format(LocalDate.now())+".zip").getPath();
        // 先写临时包，成功后整体替换：中途失败时旧包还在，不会把唯一的密码库弄丢。
        // 临时名不以 # 开头，findFiles(dir,"#","") 不会把它误当成密码库。
        File tmpFile = new File(dir, ".tmp-"+userName+".zip");
        try {
            if (!dir.exists() && !dir.mkdirs()) {
                throw new IOException("无法创建目录: " + dir.getPath());
            }
            File sourceFile= new File(cachePath());
            if (!sourceFile.exists()) {
                throw new IOException("没有可压缩的内容: " + sourceFile.getPath());
            }
            if (tmpFile.exists() && !tmpFile.delete()) {
                throw new IOException("无法清理临时压缩包: " + tmpFile.getPath());
            }
            // 1. 创建 ZipFile 对象，传入目标路径和密码
            ZipFile zipFile = new ZipFile(tmpFile.getPath(),password.toCharArray());
            try {
                // 2. 配置压缩参数
                ZipParameters parameters = new ZipParameters();
                parameters.setCompressionMethod(CompressionMethod.DEFLATE);      // 压缩算法
                parameters.setCompressionLevel(CompressionLevel.NORMAL);        // 压缩级别
                parameters.setEncryptFiles(true);                                // 开启加密
                parameters.setEncryptionMethod(EncryptionMethod.AES);            // 用 AES 加密
                parameters.setAesKeyStrength(AesKeyStrength.KEY_STRENGTH_256);  // 256 位密钥
                // 不要把 unzipped 目录本身打进包，否则解压后会多套一层，读取端扫不到文件
                parameters.setIncludeRootFolder(false);
                // 3. 判断是文件还是文件夹，分别调用不同方法
                if (sourceFile.isDirectory()) {
                    zipFile.addFolder(sourceFile,parameters);
                } else {
                    zipFile.addFile(sourceFile, parameters);
                }
            } finally {
                // 4. 关闭资源；这里抛异常就不会执行下面的 move，旧包不受影响
                zipFile.close();
            }
            Files.move(tmpFile.toPath(), new File(target).toPath(), StandardCopyOption.REPLACE_EXISTING);
            Log.d("zip","操作已完成"+target);
        } catch (ZipException e) {
            //noinspection ResultOfMethodCallIgnored
            tmpFile.delete();
            throw new RuntimeException(e);
            // 处理异常：可能是文件不存在、磁盘空间不足等
        } catch (IOException e) {
            //noinspection ResultOfMethodCallIgnored
            tmpFile.delete();
            throw new RuntimeException(e);
        }
    }
}
