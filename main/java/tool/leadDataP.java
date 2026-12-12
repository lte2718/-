package tool;

import android.util.Log;
import java.io.BufferedOutputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;

public class leadDataP {
    static List<Long> Pt=new ArrayList<>(List.of(0L)),user=new ArrayList<>(),Ps=new ArrayList<>();
    static File txtPath;
    static RandomAccessFile raf;
    public leadDataP(File inputPath) throws IOException {
        txtPath=inputPath;
        try {
           raf=new RandomAccessFile(txtPath, "r");
        }catch (java.io.FileNotFoundException e){
            throw new IOException("找不到文件");
        }
        scanProjects();
    }
    public static String readLineAt(long startPos,char stopByte) throws IOException {
        return new  String(readLineAtByte(startPos,stopByte),StandardCharsets.UTF_8);
    }
    public static byte[] readLineAtByte(long startPos, char stopByte) throws IOException {
        startPos=1+startPos;
        int BUF =32*1024;
        if (startPos < 0 || startPos > txtPath.length())
            throw new RuntimeException("startPos越界: " + startPos);
        raf.seek(startPos);ByteArrayOutputStream bos = new ByteArrayOutputStream(BUF);
        byte[] buf = new byte[BUF];
        int n;
        while ((n = raf.read(buf)) != -1) {
            for (int i = 0; i < n; i++) {
                if (buf[i] == stopByte) {
                    bos.write(buf, 0, i);              // 写入截止符之前的部分
                    return bos.toByteArray(); // 一次性解码
                }
            }
            bos.write(buf, 0, n);                      // 本块无截止符，整块攒
        }
        // 到 EOF 都没遇到
        return bos.toByteArray();

    }
    public String[] list(int idP,int idU) throws IOException {
        byte[][] bytes=listByte(idP,idU);
        String[] result=new String[bytes.length];
        for (int i=0;i<bytes.length;i++){
            result[i]=new String(bytes[i],StandardCharsets.UTF_8);
        }
        return result;
    }
    public byte[][] listByte(int idP,int idU) throws IOException {
        List<byte[]> result=new ArrayList<>();
        if (idP<=-1){
            for (int i=0;i<Pt.size();i++){
                result.add(readLineAtByte(Pt.get(i),':'));
            }
        }else {
            if (idU<=-1){
                getId(idP,idU);
                for (int i=0;i<user.size();i++){
                    result.add(readLineAtByte(user.get(i),'\n'));
                }
            }else {
                getId(idP,idU);
                for (int i=0;i<Ps.size();i++){
                    result.add(readLineAtByte(Ps.get(i),'\n'));
                }
            }
        }
        return result.toArray(new byte[0][0]);
    }
    public void getId(int idP, int idU) throws IOException {
        if (idP<=-1) {
            throw new  RuntimeException("idP请用正数");
        }
        if (idP>=Pt.size()) {
            throw new IOException("idP 越界: " + idP + "，共 " + Pt.size() + " 个项目");
        }
        // user/Ps 是静态共享的，每次都重新定位，不能依赖上一次调用留下的内容
        findId(Pt.get(idP),'-','|',user);
        if (idU<=-1) {
            return;
        }
        if (idU>=user.size()) {
            throw new IOException("idU 越界: " + idU + "，该项目共 " + user.size() + " 个用户");
        }
        findId(user.get(idU),'>','-',Ps);
    }private void findId(long seek, char keyChar, char stopChar,List<Long> list) throws IOException {
        list.clear();
        {
            raf.seek(seek+1);
            int BUF=512;byte[] buf = new byte[BUF];
            int n;long offset=seek+1;boolean afterEnter=false;
            a:
            while ((n = raf.read(buf)) != -1) {
                for (int i = 0; i < n; i++) {
                    long place=offset+i+1;
                    if (buf[i] == '\n') {
                        afterEnter = true;
                        Log.d("findId",place+" ->\\n");
                    } else if (!afterEnter) {
                        // 行内的 - > | 都只是普通内容，只有行首才表示层级。
                        // 否则用户名带连字符（user1-renamed）会把后面的密码整段截断。
                    } else if (buf[i]== keyChar) {
                        list.add(offset+i+1);
                        afterEnter = false;
                    } else if (buf[i]==stopChar) {
                        break a;
                    } else {
                        afterEnter = false;
                    }
                }offset+=n;
            }
            Log.d("findId",list.toString());
        }

    }
    // ===== 编辑 =====
    // raf 是只读打开的，且边读边写同一文件会读到被新写入污染的内容，
    // 所以统一走 readTree → 修改 → writeTree：先整棵树进内存，写临时文件再整体替换，失败不破坏原文件。

    /** 密码库的内存结构：项目名 → 用户名 → 密码 */
    private static class Tree {
        final List<String> names = new ArrayList<>();
        final List<List<String>> users = new ArrayList<>();
        final List<List<List<String>>> passwords = new ArrayList<>();
    }

    private Tree readTree() throws IOException {
        Tree tree = new Tree();
        byte[][] names = listByte(-1, -1);
        for (int i = 0; i < names.length; i++) {
            tree.names.add(new String(names[i], StandardCharsets.UTF_8));
            List<String> userList = new ArrayList<>();
            List<List<String>> passwordList = new ArrayList<>();
            byte[][] users = listByte(i, -1);
            for (int ii = 0; ii < users.length; ii++) {
                userList.add(new String(users[ii], StandardCharsets.UTF_8));
                byte[][] ps = listByte(i, ii);
                List<String> passwordItems = new ArrayList<>(ps.length);
                for (byte[] p : ps) {
                    passwordItems.add(new String(p, StandardCharsets.UTF_8));
                }
                passwordList.add(passwordItems);
            }
            tree.users.add(userList);
            tree.passwords.add(passwordList);
        }
        return tree;
    }

    private void writeTree(Tree tree) throws IOException {
        File tmp = new File(txtPath.getPath() + ".tmp");
        try (OutputStream out = new BufferedOutputStream(new FileOutputStream(tmp))) {
            for (int i = 0; i < tree.names.size(); i++) {
                writeRow(out, '|', tree.names.get(i), true);
                List<String> users = tree.users.get(i);
                List<List<String>> passwords = tree.passwords.get(i);
                for (int ii = 0; ii < users.size(); ii++) {
                    writeRow(out, '-', users.get(ii), false);
                    for (String password : passwords.get(ii)) {
                        writeRow(out, '>', password, false);
                    }
                }
            }
        } catch (IOException e) {
            //noinspection ResultOfMethodCallIgnored
            tmp.delete();
            throw e;
        }
        closeQuietly();
        Files.move(tmp.toPath(), txtPath.toPath(), StandardCopyOption.REPLACE_EXISTING);
        raf = new RandomAccessFile(txtPath, "r");
        scanProjects();
        user.clear();
        Ps.clear();
        Log.d("TAG","保存密码文件 "+txtPath);
    }

    /** 项目行是 |name:，用户/密码行是 -<tab>name / ><tab>pwd，均以换行结尾 */
    private static void writeRow(OutputStream out, char prefix, String value, boolean withColon) throws IOException {
        out.write(prefix);
        if (prefix != '|') {
            out.write(0x9);
        }
        out.write(value.getBytes(StandardCharsets.UTF_8));
        if (withColon) {
            out.write(':');
        }
        out.write('\n');
    }

    /** 内容里带换行会破坏行结构，读取端会错位 */
    private static void checkValue(String value) throws IOException {
        if (value == null || value.isEmpty()) {
            throw new IOException("内容不能为空");
        }
        if (value.indexOf('\n') >= 0 || value.indexOf('\r') >= 0) {
            throw new IOException("内容不能包含换行");
        }
    }

    /** 项目名额外不能含 ':'，读取端以 ':' 作为项目行的结束符 */
    private static void checkProjectName(String value) throws IOException {
        checkValue(value);
        if (value.indexOf(':') >= 0) {
            throw new IOException("项目名不能包含 :");
        }
    }

    /**
     * 整体替换一层（其它层不动）：
     * idP == -1 覆盖全部项目名；idU == -1 覆盖第 idP 个项目的用户（其下密码清空，避免张冠李戴）；
     * 否则覆盖该项目下第 idU 个用户的密码。
     */
    public void edit(int idP, int idU,List<String> list) throws IOException {
        if (list == null) {
            throw new IOException("list 不能为空");
        }
        for (String value : list) {
            if (idP == -1) {
                checkProjectName(value);
            } else {
                checkValue(value);
            }
        }
        Tree tree = readTree();
        if (idP == -1) {
            tree.names.clear();
            tree.names.addAll(list);
            while (tree.users.size() > list.size()) {
                tree.users.remove(tree.users.size() - 1);
                tree.passwords.remove(tree.passwords.size() - 1);
            }
            while (tree.users.size() < list.size()) {
                tree.users.add(new ArrayList<>());
                tree.passwords.add(new ArrayList<>());
            }
        } else {
            checkProject(tree, idP);
            if (idU == -1) {
                List<String> users = tree.users.get(idP);
                List<List<String>> passwords = tree.passwords.get(idP);
                users.clear();
                users.addAll(list);
                passwords.clear();
                for (int i = 0; i < list.size(); i++) {
                    passwords.add(new ArrayList<>());
                }
            } else {
                checkUser(tree, idP, idU);
                tree.passwords.get(idP).set(idU, new ArrayList<>(list));
            }
        }
        writeTree(tree);
    }

    /** 改名：只改名字，不动下级数据 */
    public void rename(int idP, int idU, int index, String value) throws IOException {
        if (idP == -1) {
            checkProjectName(value);
        } else {
            checkValue(value);
        }
        Tree tree = readTree();
        if (idP == -1) {
            checkIndex(tree.names.size(), index, "项目");
            tree.names.set(index, value);
        } else {
            checkProject(tree, idP);
            if (idU == -1) {
                checkIndex(tree.users.get(idP).size(), index, "用户");
                tree.users.get(idP).set(index, value);
            } else {
                checkUser(tree, idP, idU);
                checkIndex(tree.passwords.get(idP).get(idU).size(), index, "密码");
                tree.passwords.get(idP).get(idU).set(index, value);
            }
        }
        writeTree(tree);
    }

    /** 追加一项；新增的项目/用户不带下级数据 */
    public void add(int idP, int idU, String value) throws IOException {
        if (idP == -1) {
            checkProjectName(value);
        } else {
            checkValue(value);
        }
        Tree tree = readTree();
        if (idP == -1) {
            tree.names.add(value);
            tree.users.add(new ArrayList<>());
            tree.passwords.add(new ArrayList<>());
        } else {
            checkProject(tree, idP);
            if (idU == -1) {
                tree.users.get(idP).add(value);
                tree.passwords.get(idP).add(new ArrayList<>());
            } else {
                checkUser(tree, idP, idU);
                tree.passwords.get(idP).get(idU).add(value);
            }
        }
        writeTree(tree);
    }

    /** 删除一项及其下级数据 */
    public void remove(int idP, int idU, int index) throws IOException {
        Tree tree = readTree();
        if (idP == -1) {
            checkIndex(tree.names.size(), index, "项目");
            tree.names.remove(index);
            tree.users.remove(index);
            tree.passwords.remove(index);
        } else {
            checkProject(tree, idP);
            if (idU == -1) {
                checkIndex(tree.users.get(idP).size(), index, "用户");
                tree.users.get(idP).remove(index);
                tree.passwords.get(idP).remove(index);
            } else {
                checkUser(tree, idP, idU);
                checkIndex(tree.passwords.get(idP).get(idU).size(), index, "密码");
                tree.passwords.get(idP).get(idU).remove(index);
            }
        }
        writeTree(tree);
    }

    private static void checkProject(Tree tree, int idP) throws IOException {
        if (idP < 0 || idP >= tree.names.size()) {
            throw new IOException("idP 越界: " + idP + "，共 " + tree.names.size() + " 个项目");
        }
    }

    private static void checkUser(Tree tree, int idP, int idU) throws IOException {
        checkProject(tree, idP);
        if (idU < 0 || idU >= tree.users.get(idP).size()) {
            throw new IOException("idU 越界: " + idU + "，该项目共 " + tree.users.get(idP).size() + " 个用户");
        }
    }

    private static void checkIndex(int size, int index, String what) throws IOException {
        if (index < 0 || index >= size) {
            throw new IOException(what + "下标越界: " + index + "，共 " + size + " 项");
        }
    }

    /**
     * 扫描所有项目行首（'|'）的偏移，重建 Pt 索引。
     * 用 afterEnter 跨块记录上一个字节是否为换行，避免 \n 在块尾、| 在块首时被漏掉；
     * 初始为 true，保证文件第一行就是项目行时也能被收录。
     */
    private static void scanProjects() throws IOException {
        Pt.clear();
        raf.seek(0);
        byte[] cache = new byte[32 * 1024];
        long offset = 0;
        boolean afterEnter = true;
        int len;
        while ((len = raf.read(cache)) != -1) {
            for (int i = 0; i < len; i++) {
                if (cache[i] == '\n') {
                    afterEnter = true;
                } else {
                    if (afterEnter && cache[i] == '|') {
                        Pt.add(offset + i);
                    }
                    afterEnter = false;
                }
            }
            offset += len;
        }
    }

    private static void closeQuietly() {
        if (raf != null) {
            try { raf.close(); } catch (IOException ignored) { }
        }
    }

    public void close() throws IOException { raf.close(); }
}

