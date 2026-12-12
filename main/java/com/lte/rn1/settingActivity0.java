package com.lte.rn1;

import static com.lte.rn1.Config.*;
import static com.lte.rn1.shengChengActivity.dpToPx;
import android.annotation.SuppressLint;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.os.Bundle;
import static tool.FileTool.*;
import static tool.login.*;
import android.text.InputType;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import com.example.rn1.R;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Objects;
import tool.loginDialogListener;

public class settingActivity0 extends AppCompatActivity {

    @SuppressLint("MissingInflatedId")
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        String Goto=getIntent().getStringExtra("goto");
        byte A=-1;
        for (byte i=0;i<Config.sNA.length;i++){
            if (Objects.equals(Goto, Config.sNA[i])){
                A=i;
                break;
            }
        }

        switch (A){
            case -1 -> {
                setContentView(R.layout.setting_activity0);
                LinearLayout settingMain=findViewById(R.id.settingMain);
                Button buttonFinish=findViewById(R.id.keyFinish);
                buttonFinish.setOnClickListener(v -> finish());
                first(settingMain);
            }
            case 7 -> setUser();
            default -> {
                setContentView(R.layout.setting_activity0);
                LinearLayout settingMain=findViewById(R.id.settingMain);
                Button buttonFinish=findViewById(R.id.keyFinish);
                buttonFinish.setOnClickListener(v -> finish());
                shengChengActivity.setButtons(this,A,settingMain);
            }
        }
    }
    private void first(LinearLayout settingMain) {
        Button[] setA=new Button[Config.sNA.length];
        for (byte i=0;i<Config.sNA.length;i++){
            setA[i]=new Button(this, null, android.R.attr.buttonStyle);
            LinearLayout.LayoutParams btnParams = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    1.0f  // weight = 1
            );
            int marginPx = dpToPx(this);
            btnParams.setMargins(0, marginPx, marginPx, marginPx);
            setA[i].setLayoutParams(btnParams);
            setA[i].setText(Config.sNA[i]);
            byte finalI = i;
            setA[i].setOnClickListener(v -> {
                Intent intent=new Intent(this, settingActivity0.class);
                intent.putExtra("goto", Config.sNA[finalI]);
                startActivity(intent);
            });
            settingMain.addView(setA[i]);
        }
    }
    private void setUser(){
        setContentView(R.layout.setting_user);
        Button[] sB1=new Button[sNB[7].length];
        @SuppressLint({"MissingInflatedId", "LocalSuppress"})
        Button delUser=findViewById(R.id.btDelUser),Finish=findViewById(R.id.userFinish);
        @SuppressLint({"MissingInflatedId", "LocalSuppress"})
        Button reset=findViewById(R.id.btResetPassword);
        @SuppressLint({"MissingInflatedId", "LocalSuppress"})
        LinearLayout linearLayout=findViewById(R.id.otherUser);
        Finish.setOnClickListener(v -> finish());
        delUser.setOnClickListener(v -> new AlertDialog.Builder(this)
                .setTitle("提示").setMessage("是否删除账户")
                .setNegativeButton("是",((dialog, which) -> {
                    String path="user/"+sNB[7][config[7]];
                    if (delFolder(new File(path))){
                        sNB[7]=loadUserName(this);
                        config[7]=0;
                        finish();
                        Intent intent=new Intent(this, settingActivity0.class);
                        intent.putExtra("goto", Config.sNA[7]);
                        startActivity(intent);
                        Toast.makeText(this, "成功删除", Toast.LENGTH_SHORT).show();
                    }
                }))
                .setPositiveButton("否",null).show());
        reset.setOnClickListener(v -> {

            String userName;
            if (config[7]>0){
                userName=sNB[7][config[7]];
            } else {
                userName = "";
            }
            String path="user/"+userName;
            loginDialog(this, userName, new loginDialogListener() {
                @Override
                public void onResult(byte No,String p) {

                    Context context=settingActivity0.this;
                    AlertDialog result=new AlertDialog.Builder(context)
                            .setTitle(context.getText(R.string.resetPassword))
                            .setMessage(context.getText(R.string.login_welcome))
                            .setPositiveButton("确定",null)
                            .setNegativeButton("取消",null)
                            .setView(R.layout.login_dialog)
                            .create();
                    result.show();
                    Button btShowPassword=result.findViewById(R.id.btShowPassword);
                    EditText etUserName =result.findViewById(R.id.loginUserName),etPassword=result.findViewById(R.id.loginPassword);
                    btShowPassword.setOnClickListener(new View.OnClickListener() {
                        boolean showPassword=false;
                        @Override
                        public void onClick(View v) {
                            showPassword=!showPassword;
                            if (showPassword) {
                                etPassword.setInputType(InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD);
                            } else {
                                etPassword.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
                            }
                        }});
                    etUserName.setEnabled(false);
                    result.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v1 -> {
                        try {
                            String Password=etPassword.getText().toString();
                            if (Password.isEmpty()){etPassword.setHintTextColor(ContextCompat.getColor(context,R.color.red));
                                throw new RuntimeException("请输入新密码");}else {
                                etPassword.setHintTextColor(-10197916);}
                            String hash= hashPassword(Password);
                            if (userName.isEmpty()){
                                throw new RuntimeException("请重新登录");
                            }
                            if (createFolder(new File(file,path))&& writeFile(path+"/password",
                                    hash.getBytes(StandardCharsets.UTF_8),false)){
                                Toast.makeText(context,"设置成功",Toast.LENGTH_SHORT).show();
                                result.dismiss();
                            }else {
                                Toast.makeText(context,"出错了",Toast.LENGTH_SHORT).show();
                            }
                        } catch (RuntimeException e) {
                            shengChengActivity.Dialog(context,e.toString());
                        }
                    });
                }
                @Override
                public void onCancel(){}
            });
        });
        for (byte i=0;i<sNB[7].length;i++){
            sB1[i]=new Button(this, null, android.R.attr.buttonStyle);
            LinearLayout.LayoutParams btnParams = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    1.0f  // weight = 1
            );
            int marginPx = dpToPx(this);
            btnParams.setMargins(0, marginPx, marginPx, marginPx);
            @SuppressLint("ResourceType") ColorStateList colorStateList = new ColorStateList(
                    new int[][] {
                            new int[] { android.R.attr.state_enabled }, // 不启用状态
                            new int[]{}
                    },
                    new int[] {
                            ContextCompat.getColor(this,R.color.white),
                            ContextCompat.getColor(this,R.color.blue)//颜色（深蓝）
                    });
            sB1[i].setLayoutParams(btnParams);
            sB1[i].setText(sNB[7][i]);
            sB1[i].setBackgroundTintList(colorStateList);
            Log.d("TAG", Arrays.toString(config));
            if (i==Config.config[7]){
                sB1[i].setEnabled(false);
            }
            byte finalI = i;
            if (i>0) {
                sB1[i].setOnClickListener(v -> loginDialog(settingActivity0.this,sNB[7][finalI],new loginDialogListener() {
                    @Override
                    public void onResult(byte No,String a) {
                        finish();
                        Intent intent=new Intent(settingActivity0.this, settingActivity0.class);
                        intent.putExtra("goto", Config.sNA[7]);
                        startActivity(intent);
                    }
                    @Override
                    public void onCancel() {}
                }));
            }
            linearLayout.addView(sB1[i]);
        }
    }
}

