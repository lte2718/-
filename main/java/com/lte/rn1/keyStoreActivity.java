package com.lte.rn1;

import static com.lte.rn1.Config.config;
import static com.lte.rn1.Config.sNB;
import static com.lte.rn1.shengChengActivity.Dialog;
import static com.lte.rn1.shengChengActivity.copy;
import static tool.FileTool.delFolder;
import static tool.FileTool.findFiles;
import static tool.login.loginDialog;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Build;
import android.os.Environment;
import android.util.Log;
import android.util.TypedValue;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import com.example.rn1.R;
import java.io.File;
import java.io.IOException;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.Set;
import tool.FileTool;
import tool.Ziptool;
import tool.leadDataP;
import tool.loginDialogListener;

public class keyStoreActivity extends AppCompatActivity {
    leadDataP P;
    private LinearLayout mainlinearLayout;
    /** 当前层级：idP<=-1 为项目列表，idU<=-1 为用户列表，否则为密码列表 */
    private int idP=-1,idU=-1;
    /** 栈中存活的实例数，用来判断是否已经退出密码库 */
    private static int alive = 0;
    /** 正在跳转授权页，期间不清理缓存 */
    private boolean waitingPermission = false;
    /** 编辑模式：点击条目改为改名/删除，并多出一个“添加”入口 */
    private boolean editMode = false;
    /** 长按进入的多选状态 */
    private boolean selectMode = false;
    /** 多选时已选中的下标 */
    private final Set<Integer> selected = new LinkedHashSet<>();
    /**
     * 缓存里的密码文件被改过，退出密码库时需要重新压缩。
     * 必须静态：逐层进入时每一级都是独立的实例，子界面改完返回后，
     * 父界面的 dirty 仍是 false，改动就永远存不进 zip。
     */
    private static boolean dirty = false;
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        idP=getIntent().getIntExtra("idP",-1);
        idU=getIntent().getIntExtra("idU",-1);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.key_store);
        alive++;
        if (FileTool.file==null) {
            // 进程被系统重建后直接恢复到本界面，补齐 MainActivity 里的全局初始化
            FileTool.file=this.getExternalFilesDir(null);
            Config.loadConfig(this);
            Config.sNB[7]=tool.login.loadUserName(this);
        }
        mainlinearLayout=findViewById(R.id.showKey);
        Button buttonFinish=findViewById(R.id.keyFinish);
        buttonFinish.setOnClickListener(v -> finish());
        Button btEditContext=findViewById(R.id.editContext);
        btEditContext.setOnClickListener(v -> {
            editMode=!editMode;
            selectMode=false;
            selected.clear();
            btEditContext.setText(editMode?R.string.editDone:R.string.editContext);
            showPasswordFile(idP,idU);
        });
        if (!showPasswordFile(idP,idU)) {
            Toast.makeText(this,"找不到密码文件",Toast.LENGTH_LONG).show();
            askPasswordThenUnzip(idP,idU);
        }
    }

    /** 读取缓存里的密码文件并铺出按钮，返回是否成功 */
    private boolean showPasswordFile(int idP,int idU){
        File yk=null;
        try {
            yk=FileTool.findFiles(new File(Ziptool.cachePath()),"",".txt");
        } catch (IOException e) {
            // 缓存目录不存在或还是空的：这是“还没加载”的正常状态，不是错误。
            // 不弹异常框，交给调用方去登录/解压。
            return false;
        }
        if (yk==null||!yk.exists()) {
            return false;
        }
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && !Environment.isExternalStorageManager()) {
                waitingPermission = true;
            }
            Ziptool.CheckPermission(this);
            if (P!=null) {
                // leadDataP 内部的 raf 是静态共享的，关闭失败不影响重新打开
                try { P.close(); } catch (IOException ignored) { }
            }
            P=new leadDataP(yk);
            mainlinearLayout.removeAllViews();
            addBt(P,mainlinearLayout,idP,idU);
            return true;
        } catch (IOException|java.lang.NullPointerException e) {
            new AlertDialog.Builder(this).setTitle(R.string.error)
                    .setPositiveButton("yes",null)
                    .setMessage(e.toString()).show();
            return false;
        }
    }

    /**
     * 缓存里没有密码文件时：重新登录并解压。
     * 失败只提示，不再重启本 Activity —— 否则新界面又找不到文件，会死循环弹登录框。
     */
    private void askPasswordThenUnzip(int idP,int idU){
        loginDialog(this,sNB[7][config[7]],new loginDialogListener() {
            @Override
            public void onResult(byte No,String password) {
                File vault;
                try {
                    vault=Ziptool.findVault(sNB[7][No]);
                } catch (IOException e) {
                    // 两个位置都没有密码库：当作空密码库起步，不弹异常框
                    try {
                        Ziptool.createEmptyVault();
                    } catch (IOException | RuntimeException ex) {
                        Dialog(keyStoreActivity.this,ex.toString());
                        return;
                    }
                    if (!showPasswordFile(idP,idU)) {
                        Toast.makeText(keyStoreActivity.this,"无法创建空密码库",Toast.LENGTH_LONG).show();
                    }
                    return;
                }
                try {
                    Ziptool.unzip(vault,password);
                } catch (Ziptool.PasswordException e) {
                    Toast.makeText(keyStoreActivity.this,"解压密码错误",Toast.LENGTH_LONG).show();
                    return;
                } catch (IOException e) {
                    Dialog(keyStoreActivity.this,e.toString());
                    return;
                }
                if (!showPasswordFile(idP,idU)) {
                    Toast.makeText(keyStoreActivity.this,"解压完成，但没找到密码文件",Toast.LENGTH_LONG).show();
                }
            }
            @Override
            public void onCancel() {}
        });
    }
    public void addBt(leadDataP leadDataP,LinearLayout linearLayout,int idP,int idU){
        String[] list;
        try {
            list =leadDataP.list(idP,idU);
            Log.d("list", Arrays.toString(list));
        for (int g=0;g<list.length;g++){
            int finalG=g;
            Intent intent=new Intent(this,keyStoreActivity.class);
            addItem(this,linearLayout,list[g],v -> {
                Log.d("b", "dian" + list[finalG]);
                if (editMode) {
                    if (selectMode) {
                        toggleSelect(finalG);
                    } else {
                        showItemDialog(finalG,list[finalG]);
                    }
                    return;
                }
                if (idP<=-1) {
                    intent.putExtra("idP",finalG);
                    startActivity(intent);
                }else if (idU<=-1){
                    intent.putExtra("idP",idP);
                    intent.putExtra("idU",finalG);
                    startActivity(intent);
                }
                else {
                    copy(list[finalG], this);
                    Toast.makeText(this,R.string.coped,Toast.LENGTH_SHORT).show();
                }
            },v -> {
                // 长按：编辑模式下进入多选；非编辑模式不拦截
                if (!editMode) {
                    return false;
                }
                if (!selectMode) {
                    selectMode=true;
                    selected.clear();
                }
                toggleSelect(finalG);
                return true;
            },selected.contains(finalG));}
        if (editMode) {
            if (Ziptool.vaultFromLegacy()) {
                addItem(this,linearLayout,getString(R.string.syncLegacy)+(Ziptool.syncLegacy?"：开":"：关"),
                        v -> {
                            Ziptool.syncLegacy=!Ziptool.syncLegacy;
                            showPasswordFile(idP,idU);
                        },null,false);
            }
            if (selectMode) {
                addItem(this,linearLayout,getString(R.string.deleteSelected)+"("+selected.size()+")",
                        v -> confirmDeleteSelected(),null,false);
                addItem(this,linearLayout,getString(R.string.cancelSelect),
                        v -> {
                            selectMode=false;
                            selected.clear();
                            showPasswordFile(idP,idU);
                        },null,false);
            } else {
                addItem(this,linearLayout,getString(R.string.addItem),v -> showAddDialog(),null,false);
            }
        }
        }catch(IOException e){
        Log.d("Error",e.toString());
        Dialog(this,e.toString());
    }
    }

    /** 多选：切换某一项的选中状态 */
    private void toggleSelect(int index){
        if (!selected.remove(index)) {
            selected.add(index);
        }
        showPasswordFile(idP,idU);
    }

    private void confirmDeleteSelected(){
        if (P==null) {
            Toast.makeText(this,"密码文件未加载",Toast.LENGTH_SHORT).show();
            return;
        }
        if (selected.isEmpty()) {
            Toast.makeText(this,"没有选中任何项",Toast.LENGTH_SHORT).show();
            return;
        }
        new AlertDialog.Builder(this)
                .setTitle(R.string.del)
                .setMessage("确定删除选中的 "+selected.size()+" 项？")
                .setPositiveButton(R.string.Yes,(d,w)-> deleteSelected())
                .setNegativeButton(R.string.No,null)
                .show();
    }

    /** 批量删除：从大到小删，避免删掉一项后后面的下标错位 */
    private void deleteSelected(){
        int[] indexes=new int[selected.size()];
        int i=0;
        for (int index : selected) {
            indexes[i++]=index;
        }
        Arrays.sort(indexes);
        try {
            for (int k=indexes.length-1;k>=0;k--) {
                P.remove(idP,idU,indexes[k]);
            }
            dirty=true;
        } catch (IOException e) {
            Log.d("Error",e.toString());
            Dialog(this,e.toString());
        }
        selectMode=false;
        selected.clear();
        showPasswordFile(idP,idU);
    }

    /** 编辑模式：点击某一项，可改名或删除 */
    private void showItemDialog(int index,String current){
        EditText et=new EditText(this);
        et.setText(current);
        new AlertDialog.Builder(this)
                .setTitle(R.string.editContext)
                .setView(et)
                .setPositiveButton(R.string.Yes,(d,w)->{
                    String value=et.getText().toString();
                    if (value.isEmpty()) {
                        Toast.makeText(this,"内容不能为空",Toast.LENGTH_SHORT).show();
                        return;
                    }
                    applyEdit(index,value,false);
                })
                .setNeutralButton(R.string.del,(d,w)-> applyEdit(index,null,true))
                .setNegativeButton(R.string.No,null)
                .show();
    }

    /** 编辑模式：新增一项 */
    private void showAddDialog(){
        EditText et=new EditText(this);
        new AlertDialog.Builder(this)
                .setTitle(R.string.addItem)
                .setView(et)
                .setPositiveButton(R.string.Yes,(d,w)->{
                    String value=et.getText().toString();
                    if (value.isEmpty()) {
                        Toast.makeText(this,"内容不能为空",Toast.LENGTH_SHORT).show();
                        return;
                    }
                    applyEdit(-1,value,false);
                })
                .setNegativeButton(R.string.No,null)
                .show();
    }

    /** 把改动写回密码文件；index<0 表示追加，remove 为 true 表示删除该项 */
    private void applyEdit(int index,String value,boolean remove){
        if (P==null) {
            Toast.makeText(this,"密码文件未加载",Toast.LENGTH_SHORT).show();
            return;
        }
        try {
            if (remove) {
                P.remove(idP,idU,index);
            }else if (index<0) {
                P.add(idP,idU,value);
            }else {
                P.rename(idP,idU,index,value);
            }
            dirty=true;
            showPasswordFile(idP,idU);
        } catch (IOException e) {
            Log.d("Error",e.toString());
            Dialog(this,e.toString());
        }
    }

    /** 退出密码库时把改动重新压缩成 zip */
    private void saveIfDirty(){
        if (!dirty) {
            return;
        }
        dirty=false;
        String password=MainActivity.password;
        if (password==null||password.isEmpty()) {
            Toast.makeText(this,"没有可用的登录密码，改动未保存",Toast.LENGTH_LONG).show();
            return;
        }
        if (config[7]<=0||config[7]>=sNB[7].length) {
            Toast.makeText(this,"未登录账户，改动未保存",Toast.LENGTH_LONG).show();
            return;
        }
        try {
            Ziptool.zip(password,this,sNB[7][config[7]]);
            if (Ziptool.syncLegacy && Ziptool.vaultFromLegacy()) {
                try {
                    Ziptool.zipLegacy(password,this,sNB[7][config[7]]);
                } catch (RuntimeException e) {
                    Log.d("Cache","旧包同步失败: "+e);
                    Toast.makeText(this,"新密码库已保存，但旧包同步失败",Toast.LENGTH_LONG).show();
                    return;
                }
            }
            Toast.makeText(this,"已保存",Toast.LENGTH_SHORT).show();
        } catch (RuntimeException e) {
            Log.d("Cache","保存失败: "+e);
            Toast.makeText(this,"保存失败: "+e.getMessage(),Toast.LENGTH_LONG).show();
        }
    }
    private static void addItem(Context context, LinearLayout parent,
                                String text, android.view.View.OnClickListener clickListener) {
        addItem(context, parent, text, clickListener, null, false);
    }

    private static void addItem(Context context, LinearLayout parent, String text,
                                android.view.View.OnClickListener clickListener,
                                android.view.View.OnLongClickListener longClickListener,
                                boolean selected) {
        Button btn = new Button(context);
        // 1. 文字
        btn.setText(text);
        btn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        btn.setTextColor(ContextCompat.getColor(context,R.color.black));
        btn.setAllCaps(false);              // 不自动大写
        btn.setGravity(android.view.Gravity.CENTER_VERTICAL | android.view.Gravity.START);
        btn.setPadding(dp(context, 16), 0, dp(context, 16), 0);
        // 2. 背景：浅灰圆角，无阴影；被选中时整行铺蓝底
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(ContextCompat.getColor(context, selected ? R.color.blue : R.color.white));
        bg.setCornerRadius(dp(context, 4));
        btn.setBackground(bg);
        btn.setElevation(0f);
        btn.setStateListAnimator(null);     // 去掉 Material 默认抬升动画
        if (!selected) {
            TypedValue out = new TypedValue();
            context.getTheme().resolveAttribute(
                    android.R.attr.selectableItemBackground, out, true);
            btn.setBackgroundResource(out.resourceId);   // 自带点击涟漪
        }
        // 3. 尺寸与间距
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(context, 48));
        lp.bottomMargin = dp(context, 8);
        btn.setLayoutParams(lp);
        btn.setOnClickListener(clickListener);
        if (longClickListener != null) {
            btn.setOnLongClickListener(longClickListener);
        }
        parent.addView(btn);
    }

    private static int dp(Context c, int v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }
    @Override
    protected void onResume() {
        super.onResume();
        waitingPermission = false;
    }
    /**
     * 缓存只在“退出密码库”时清理。
     * onPause 在每次进入下一级时都会触发，那时清理会把上一级正在用的缓存删掉；
     * 改用 onStop（新界面完全可见后才回调）并配合实例计数，逐层进入不再误删。
     */
    @Override
    protected void onStop() {
        super.onStop();
        if (waitingPermission || isChangingConfigurations()) {
            return;
        }
        if (alive <= 1) {
            saveIfDirty();
            clearCache();
        }
    }
    @Override
    protected void onDestroy() {
        super.onDestroy();
        alive--;
        if (alive <= 0 && !isChangingConfigurations()) {
            saveIfDirty();
            clearCache();
        }
    }
    /** 清理解压缓存；目录不存在时静默跳过 */
    private static void clearCache() {
        try {
            File dir = new File(Ziptool.cachePath());
            if (!dir.exists()) {
                return;
            }
            if (delFolder(dir)) {
                Log.d("Cache","缓存文件已删除");
            }else {
                Log.d("Cache","缓存文件删除错误");
            }
        } catch (IllegalStateException e) {
            Log.d("Cache","缓存目录未初始化，跳过删除");
        }
    }
}
