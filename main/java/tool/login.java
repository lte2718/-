package tool;

import static com.lte.rn1.Config.*;
import static tool.FileTool.*;
import android.app.AlertDialog;
import android.content.Context;
import android.text.InputType;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Toast;
import androidx.core.content.ContextCompat;
import com.example.rn1.R;
import com.lte.rn1.Config;
import com.lte.rn1.MainActivity;
import com.lte.rn1.shengChengActivity;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Objects;

public class login {
    public static void loginDialog(Context context,String userName,loginDialogListener listener) {
        // 复用我们上面学的 AlertDialog.Builder 写法
        AlertDialog result=new AlertDialog.Builder(context)
                .setTitle(context.getText(R.string.login))
                .setMessage(context.getText(R.string.login_welcome))
                .setPositiveButton(R.string.Yes,null)
                .setNegativeButton(R.string.No,null)
                .setView(R.layout.login_dialog)
                .create();
        result.show();
        EditText etUserName =result.findViewById(R.id.loginUserName),etPassword=result.findViewById(R.id.loginPassword);
        etUserName.setText(userName);
        result.getButton(AlertDialog.BUTTON_NEGATIVE).setOnClickListener(v -> {
            listener.onCancel();
            result.dismiss();
        });
        Button btShowPassword=result.findViewById(R.id.btShowPassword);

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
            }
        });
        result.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String UserName = etUserName.getText().toString(),Password=etPassword.getText().toString();
            try {
                if (UserName.isEmpty()){etUserName.setHintTextColor(ContextCompat.getColor(context,R.color.red));
                    throw new RuntimeException("请输入用户名");}else {
                    etUserName.setHintTextColor(-10197916);}
                if (Password.isEmpty()){etPassword.setHintTextColor(ContextCompat.getColor(context,R.color.red));
                    throw new RuntimeException("请输入密码");}else {
                    etPassword.setHintTextColor(-10197916);}
                byte No=0;String path="user/"+UserName;
                if (Config.sNB[7]!=null) {
                    for (byte i=1; i<Config.sNB[7].length; i++){
                        if (Objects.equals(Config.sNB[7][i], UserName)) {
                            No=i;
                            break;
                        }
                    }
                }
                if (No!=0){
                    if (verifyPassword(Password, readFile(path+"/password"))) {
                        Toast.makeText(context,R.string.loginSuccess,Toast.LENGTH_SHORT).show();
                        config[7]=No;
                        MainActivity.key=Config.sha1(Password);
                        MainActivity.password=Password;
                        Log.d("TAG","key="+MainActivity.key);
                        result.dismiss();
                        listener.onResult(No,Password);
                    }else {
                        throw new RuntimeException("密码错误");
                    }
                }else {
                    new AlertDialog.Builder(context)
                            .setTitle(R.string.tip)                // 标题
                            .setMessage("用户名不存在，是否创建该账户") // 内容
                            .setPositiveButton(R.string.Yes, (dialog, which) -> {
                                String hash= hashPassword(Password);
                                if (createFolder(new File(file,path))&& writeFile(path+"/password",
                                        hash.getBytes(StandardCharsets.UTF_8),false)) {
                                    Toast.makeText(context, "已创建", Toast.LENGTH_SHORT).show();
                                    sNB[7]=loadUserName(context);
                                    byte N=0;
                                    for (byte i=1; i<Config.sNB[7].length; i++){
                                        if (Objects.equals(Config.sNB[7][i], UserName)) {
                                            N=i;
                                            break;
                                        }
                                    }
                                    result.dismiss();
                                    config[7]=N;
                                    MainActivity.key=Config.sha1(Password);
                                    MainActivity.password=Password;
                                    listener.onResult(N,Password);
                                }
                                else {
                                    Toast.makeText(context, "创建失败", Toast.LENGTH_SHORT).show();
                                    result.dismiss();
                                }
                            })
                            .setNegativeButton(R.string.No, null) // null 表示点击取消只关闭弹窗，不做事
                            .show(); // 必须调用 show() 才能显示
                }
            } catch (RuntimeException e) {
                shengChengActivity.Dialog(context,e.toString());
            }
        });
    }
    public static String[] loadUserName(Context context){
        File fileUser=context.getExternalFilesDir(null);
        if (createFolder(new File(file,"user"))) {
            File resultN =new File(fileUser,"user");
            File[] resultF=resultN.listFiles();
            if (resultF!=null) {
                String[] result=new String[resultF.length+1];
                for (int i = 1; i<= resultF.length; i++){
                    result[i]=resultF[i-1].getName();
                }
                result[0]="无用户";
                Log.d("TAG", "userName = " + Arrays.toString(result));
                if (config[7]>=result.length){
                    config[7]=0;
                }
                return result;
            }else {
                Log.d("TAG", "user is null: ");
                return new String[]{"无用户"};
            }
        }else {
            Toast.makeText(context,"无法创建用户文件夹",Toast.LENGTH_SHORT).show();
            Log.d("TAG", "createFolds=false");
            return new String[]{"无用户"};
        }
    }
}
