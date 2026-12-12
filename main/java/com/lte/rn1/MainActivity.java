package com.lte.rn1;

import static com.lte.rn1.Config.*;
import static tool.FileTool.createFolder;
import static tool.FileTool.delFolder;
import static tool.FileTool.file;
import static tool.FileTool.findFiles;
import static tool.FileTool.writeFile;
import static tool.login.*;
import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.widget.Button;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import com.example.rn1.R;
import java.io.File;
import java.io.IOException;
import tool.FileTool;
import tool.Ziptool;
import tool.loginDialogListener;

public class MainActivity extends AppCompatActivity {
    public static String key=null;
    /** 登录明文密码，仅内存暂存：编辑密码库后重新压缩时要用它加密 */
    public static String password=null;
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.main_activity);
        FileTool.file=this.getExternalFilesDir(null);
        Config.sNB0[0]=Config.versionName(this);
        Config.loadConfig(this);
        Config.sNB[7]=loadUserName(this);
        String userName;
        if (config[7]>0){
            userName = sNB[7][config[7]];
            config[7]=0;
        }else {
            userName="";
        }
        createFolder(new File(Ziptool.cachePath()));
        Button toSetting=findViewById(R.id.buttonSetting),toLogin=findViewById(R.id.buttonLogin);
        loginDialog(this,userName,new loginDialogListener() {
            @Override
            public void onResult(byte No,String password) {toLogin.setText(sNB[7][No]);
             try {
                 Ziptool.CheckPermission(MainActivity.this);
                 File vault;
                 try {
                     vault=Ziptool.findVault(sNB[7][No]);
                 } catch (IOException e) {
                     // 这个账户还没有密码库：先放一个空文件占位，进密码库时就是空的
                     Ziptool.createEmptyVault();
                     return;
                 }
                 Ziptool.unzip(vault,password);
                } catch (Ziptool.PasswordException e) {
                  Toast.makeText(MainActivity.this,"解压密码错误",Toast.LENGTH_LONG).show();
                } catch (IOException | RuntimeException e) {
                  shengChengActivity.Dialog(MainActivity.this,e.toString());
                }
            }@Override
            public void onCancel() {}
        });
        Button toShengChengActivity=findViewById(R.id.g),toInfo=findViewById(R.id.buttonInfo);
        Button zip=findViewById(R.id.k);
        Intent intentSC=new Intent(this, shengChengActivity.class);
        Intent intentST=new Intent(this, settingActivity0.class);
        toShengChengActivity.setOnClickListener(v -> startActivity(intentSC));
        toInfo.setOnClickListener(v -> new AlertDialog.Builder(this)
                .setTitle("关于")                // 标题
                .setMessage(Config.sNB0[0]+"\n由LTE一人制作哟") // 内容
                .setPositiveButton(R.string.Yes,null)
                .setNegativeButton(R.string.No,null) // null 表示点击取消只关闭弹窗，不做事
                .show());
        toLogin.setOnClickListener(v -> {
            Intent intent=new Intent(this, settingActivity0.class);
            intent.putExtra("goto", Config.sNA[7]);
            startActivity(intent);
        });
        zip.setOnClickListener(v -> {
            Intent intent=new Intent(this,keyStoreActivity.class);
            startActivity(intent);
        });
        toSetting.setOnClickListener(v -> startActivity(intentST));
    }
    @Override
    protected void onPause() {
        super.onPause();
        saveConfig();
    }
}
