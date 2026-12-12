package tool;

public interface loginDialogListener {
    void onResult(byte No,String password); // 点击确定，返回密码

    void onCancel();                // 点击取消
}
