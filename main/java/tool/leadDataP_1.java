package tool;

import android.util.Log;

import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

public class leadDataP_1 {
    static List<Long> Pt=new ArrayList<>(List.of(0L)),user=new ArrayList<>(),Ps=new ArrayList<>();
    static File txtPath;
    public leadDataP_1(File inputPath) throws IOException {
        txtPath=inputPath;
        Pt.clear();
        if (txtPath!=null){
            long offset = 0;  // 记录当前块在文件中的起始位置，用 long 防溢出
            byte[] buffer = new byte[1];
            try (BufferedInputStream bis = new BufferedInputStream(new FileInputStream(txtPath))) {
                int len;
                boolean afterEnter=false;
                while ((len = bis.read(buffer)) != -1) {
                    switch (buffer[0]){
                        case '\n' ->afterEnter=true;
                        case '|' -> {
                            if (afterEnter) {
                                Pt.add(offset);
                                afterEnter=false;
                            }
                        }
                        default -> afterEnter=false;
                    }
                    offset += len;                  // 累加，为下一块做准备
                }
            }
        }
    }
    private String readLineAt(long startPos,char stopByte) throws IOException {
        startPos=1+startPos;
        int BUF =32*1024;
        if (startPos < 0 || startPos > txtPath.length())
            throw new RuntimeException("startPos越界: " + startPos);
        try (RandomAccessFile raf = new RandomAccessFile(txtPath, "r")) {
            raf.seek(startPos);
            ByteArrayOutputStream bos = new ByteArrayOutputStream(BUF);
            byte[] buf = new byte[BUF];
            int n;
            while ((n = raf.read(buf)) != -1) {
                for (int i = 0; i < n; i++) {
                    if (buf[i] == stopByte) {
                        bos.write(buf, 0, i);              // 写入截止符之前的部分
                        return bos.toString(StandardCharsets.UTF_8.name()); // 一次性解码
                    }
                }
                bos.write(buf, 0, n);                      // 本块无截止符，整块攒
            }
            // 到 EOF 都没遇到
            return bos.toString(StandardCharsets.UTF_8.name());
        }
    }
    public String[] list(int idP,int idU) throws IOException {
        List<String> result=new ArrayList<>();
        if (idP<=-1){
            for (int i=0;i<Pt.size();i++){
                result.add(readLineAt(Pt.get(i),':'));
            }
        }else {
            if (idU<=-1){
                getId(idP,idU);
                for (int i=0;i<user.size();i++){
                    result.add(readLineAt(user.get(i),'\n'));
                }
            }else {
                getId(idP,idU);
                for (int i=0;i<Ps.size();i++){
                    result.add(readLineAt(Ps.get(i),'\n'));
                }
            }
        }
        return result.toArray(new String[0]);
    }
    public void getId(int idP, int idU) throws IOException {
        if (idP<=-1) {
            throw new  RuntimeException("idP请用正数");
        }else {
            if (idU<=-1) {
                findId(Pt.get(idP),'-','|',user);
            }else findId(user.get(idU),'>','-',Ps);
        }
    }private void findId(long seek, char keyChar, char stopChar,List<Long> list) throws IOException {
        list.clear();
        try (RandomAccessFile raf = new RandomAccessFile(txtPath, "r")) {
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
                    } else if (buf[i]== keyChar) {
                        if (afterEnter) {
                            list.add(offset+i+1);
                            Log.d("findId",place+" ->key"+keyChar);
                            afterEnter = false;
                        }
                    } else if (buf[i]==stopChar) {
                        Log.d("findId",place+" ->stop"+stopChar);
                        break a;
                    } else {
                        afterEnter = false;
                        Log.d("findId",place+" --"+(char)buf[i]);
                    }
                }offset+=n;
            }
            Log.d("findId",list.toString());
        }
    }
}
