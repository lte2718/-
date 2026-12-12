package com.lte.rn1;

import android.content.Context;
import android.content.pm.PackageManager;
import android.util.Log;
import android.widget.Toast;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import at.favre.lib.crypto.bcrypt.BCrypt;
import tool.FileTool;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
public class Config{
    public static byte[] config;
    public static void loadConfig(Context context) {
        File dir=new File(FileTool.file,"config");
        try (FileInputStream fis = new FileInputStream(dir)) {
            // 获取文件大小，创建一个正好容纳数据的 byte[]
            int fileSize = fis.available();
            byte[] data = new byte[fileSize];
            // 一次性读取全部数据
            int bytesRead = fis.read(data);
            fis.close();
            if (bytesRead == fileSize) {
                Toast.makeText(context, "配置读取成功，大小："+data.length+"来源"+ dir,Toast.LENGTH_SHORT).show();
                config=data;
            } else {
                // 理论上不会发生，但保留处理逻辑
                Toast.makeText(context, "配置读取不完整", Toast.LENGTH_SHORT).show();
                config=new byte[8];
            }
        } catch (FileNotFoundException e) {
            //Toast.makeText(context, "生成新配置", Toast.LENGTH_SHORT).show();
            config=new byte[8];
        } catch (IOException e) {
            Toast.makeText(context, "配置读取失败："+e.getMessage(), Toast.LENGTH_SHORT).show();
            config=new byte[8];
        }
    }
    public static void saveConfig(){
        String fileName = "config";
        File dir=new File(FileTool.file,fileName);
        try (FileOutputStream fos = new FileOutputStream(dir,false)) {
            fos.write(config);
            Log.d("TAG","配置保存成功");
        } catch (IOException e) {
            Log.d("TAG","配置保存失败"+ e);
        }
    }
    public static String versionName(Context context){
        String versionName;
        try {
            versionName ="version"+context.getPackageManager().getPackageInfo(context.getPackageName(), 0).versionName+",android";
        } catch (PackageManager.NameNotFoundException e) {
            versionName="未知版本号"+e;
        }
       return versionName;
    }
    static String[] sNB0={"version","made by LTe"};
    static String[] sNB1={"中文","其","实","没","有","任何","作用"},sNB2={"",""};
    static String[] sNB3={"rn1"};
    static String[] sNB4={"字符","数字字母","数字"};
    static String[] sNB5={"数字","字符"},sNB7={"n"};
    static String[] sNB6={"全手动","复制结果不清除","复制结果退出后清除"};
    static String[] sNA={"关于","语言","暂无","生成方法","输出类型","输入类型","所有结果处理","用户"};
    public static String[][] sNB={sNB0,sNB1,sNB2,sNB3, sNB4,sNB5,sNB6,sNB7};
    public static String hashPassword(String plainPassword) {
        if (plainPassword == null || plainPassword.isEmpty()) {
            return null;
        }
        // BCrypt 会自动生成随机盐，并返回一个包含盐和哈希的 60 位字符串
        return BCrypt.withDefaults().hashToString(12, plainPassword.toCharArray());
        // 参数 12 是强度（2^12 轮），推荐 10-12，太高会影响性能
    }
    public static boolean verifyPassword(String plainPassword, String storedHash) {
        if (plainPassword == null || plainPassword.isEmpty() || storedHash == null) {
            return false;
        }
        // 验证器会自动从 storedHash 中提取盐，再计算明文哈希进行比对
        return BCrypt.verifyer().verify(
                plainPassword.toCharArray(),
                storedHash
        ).verified;
    }
    public static String sha1(String input) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-1");
            return new String(digest.digest(input.getBytes(StandardCharsets.UTF_8)),StandardCharsets.UTF_8);
        } catch (NoSuchAlgorithmException e) {
            // 理论上不会发生
            Log.d("TAG","SHA-1 算法不可用"+e);
            return null;
        }
    }
}