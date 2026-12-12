// SPDX-License-Identifier: Apache-2.0
package io.touchbud.legacyadb.tester;

import android.app.Activity;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.text.InputType;
import android.view.WindowManager;
import android.widget.*;
import dadb.AdbKeyPair;
import java.io.*;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;

public final class MainActivity extends Activity {
    private static final AtomicBoolean ACTIVE = new AtomicBoolean(false);
    private EditText host, port, model;
    private CheckBox allowKey, large;
    private Spinner frameProfile;
    private static final int[] FRAME_LIMITS = {512, 1024, 2048, 4096};
    private Button start, resumeTest, export, share;
    private TextView status, output;
    private ScrollView scroll;
    private File lastReport;
    private final StringBuilder displayed = new StringBuilder();
    private static final int EXPORT = 10;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        ScrollView root = new ScrollView(this);
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        int p = (int)(16 * getResources().getDisplayMetrics().density);
        panel.setPadding(p,p,p,p);
        root.addView(panel);
        TextView heading = new TextView(this);
        heading.setText("Legacy ADB Tester");
        heading.setTextSize(24);
        panel.addView(heading);
        TextView subtitle = new TextView(this);
        subtitle.setText("Touchbud / Feedex Ltd. • Balázs Szaradics MSc.\n"
                + "Android " + Build.VERSION.RELEASE + " / API " + Build.VERSION.SDK_INT
                + "\nSource: " + BuildConfig.SOURCE_COMMIT.substring(0,12));
        panel.addView(subtitle);
        TextView explanation = new TextView(this);
        explanation.setText("Authorized private LAN or loopback ADB only. No installation, root, port enabling or arbitrary shell commands. Uses temporary files and removes them after each transfer. Select a test device with adequate free space.");
        panel.addView(explanation);
        host = field(panel,"Target IPv4 address","127.0.0.1",InputType.TYPE_CLASS_TEXT);
        port = field(panel,"ADB port","5555",InputType.TYPE_CLASS_NUMBER);
        model = field(panel,"Expected ro.product.model",Build.MODEL,InputType.TYPE_CLASS_TEXT);
        allowKey = new CheckBox(this);
        allowKey.setText("Allow new ADB key authorization prompt (approve on target)");
        panel.addView(allowKey);
        large = new CheckBox(this);
        large.setText("Include optional 50 MiB transfer (1 and 10 MiB always tested)");
        panel.addView(large);
        TextView profileLabel = new TextView(this);
        profileLabel.setText("Legacy SYNC maximum frame (includes 8-byte header)");
        panel.addView(profileLabel);
        frameProfile = new Spinner(this);
        ArrayAdapter<String> profiles = new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_item,
                new String[]{"512 bytes", "1024 bytes (recommended first)", "2048 bytes", "4096 bytes"});
        profiles.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        frameProfile.setAdapter(profiles);
        frameProfile.setSelection(1);
        panel.addView(frameProfile);
        start = new Button(this); start.setText("Run hardware tests"); panel.addView(start);
        resumeTest = new Button(this); resumeTest.setText("Run local resume test (no ADB)"); panel.addView(resumeTest);
        status = new TextView(this); status.setText("Ready — no test started."); panel.addView(status);
        output = new TextView(this);
        output.setTextIsSelectable(true);
        output.setTypeface(android.graphics.Typeface.MONOSPACE);
        scroll = new ScrollView(this);
        scroll.addView(output);
        panel.addView(scroll,new LinearLayout.LayoutParams(-1,(int)(260*getResources().getDisplayMetrics().density)));
        export = new Button(this); export.setText("Export report"); panel.addView(export);
        share = new Button(this); share.setText("Share report text"); panel.addView(share);
        setContentView(root);
        start.setOnClickListener(v -> begin());
        resumeTest.setOnClickListener(v -> beginResumeTest());
        export.setOnClickListener(v -> {
            if(lastReport == null) return;
            Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
            i.addCategory(Intent.CATEGORY_OPENABLE);
            i.setType("text/plain");
            i.putExtra(Intent.EXTRA_TITLE,lastReport.getName());
            try { startActivityForResult(i,EXPORT); }
            catch(android.content.ActivityNotFoundException e) {
                toast("No document picker installed. Use Share report text.");
            }
        });
        share.setOnClickListener(v -> {
            if(lastReport == null) return;
            try {
                Intent i = new Intent(Intent.ACTION_SEND);
                i.setType("text/plain");
                i.putExtra(Intent.EXTRA_TEXT,readReport(lastReport));
                startActivity(Intent.createChooser(i,"Share qualification report"));
            } catch(Exception e) { toast("Report sharing unavailable: "+e.getClass().getSimpleName()); }
        });
        File[] reports = new File(getFilesDir(),"reports").listFiles((dir,name)->name.endsWith(".md"));
        if(reports != null && reports.length>0 && !ACTIVE.get()) {
            Arrays.sort(reports,Comparator.comparingLong(File::lastModified).reversed());
            lastReport=reports[0];
            try {
                String previous=readReport(lastReport);
                output.setText(previous);
                status.setText("Previous saved report — check Result before sharing.");
            } catch(IOException e) { lastReport=null; }
        }
        setBusy(ACTIVE.get());
    }

    private EditText field(LinearLayout parent,String label,String initial,int type) {
        TextView text=new TextView(this); text.setText(label); parent.addView(text);
        EditText edit=new EditText(this); edit.setSingleLine(true); edit.setInputType(type);
        edit.setText(initial); parent.addView(edit); return edit;
    }

    private static boolean privateIpv4(String host) {
        String[] parts=host.split("\\.",-1);
        if(parts.length!=4)return false;
        int[] a=new int[4];
        for(int i=0;i<4;i++) {
            if(!parts[i].matches("0|[1-9][0-9]{0,2}"))return false;
            a[i]=Integer.parseInt(parts[i]); if(a[i]>255)return false;
        }
        return a[0]==127 || a[0]==10 || (a[0]==172 && a[1]>=16 && a[1]<=31)
                || (a[0]==192 && a[1]==168);
    }

    private void begin() {
        String target=host.getText().toString().trim();
        String expected=model.getText().toString().trim();
        int number;
        try { number=Integer.parseInt(port.getText().toString().trim()); }
        catch(NumberFormatException e) {toast("Invalid port");return;}
        if(!privateIpv4(target)||number<1||number>65535||expected.isEmpty()){
            toast("Use a private IPv4 address, valid port and exact target model.");return;
        }
        if(!ACTIVE.compareAndSet(false,true)){toast("A test is already running.");return;}
        boolean offer=allowKey.isChecked();
        int frameLimit=FRAME_LIMITS[frameProfile.getSelectedItemPosition()];
        int[] sizes=large.isChecked()?new int[]{1,10,50}:new int[]{1,10};
        lastReport=null; displayed.setLength(0); output.setText("");
        setBusy(true);
        status.setText("Running — approve the target's authorization prompt if requested.");
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        new Thread(()->{
            File resultFile=null;
            int result=1;
            try {
                File reports=new File(getFilesDir(),"reports");
                if(!reports.isDirectory()&&!reports.mkdirs())throw new IOException("Report folder unavailable");
                SimpleDateFormat format=new SimpleDateFormat("yyyyMMdd'T'HHmmssSSS'Z'",Locale.US);
                format.setTimeZone(TimeZone.getTimeZone("UTC"));
                resultFile=new File(reports,"hardware-report-"+format.format(new Date())+"-"+UUID.randomUUID()+".md");
                if(!resultFile.createNewFile())throw new IOException("Report exists");
                try(PrintWriter report=new PrintWriter(new OutputStreamWriter(new FileOutputStream(resultFile),"UTF-8"))){
                    report.println("# Legacy ADB hardware qualification — Android host");
                    report.println("UTC: "+format.format(new Date()));
                    report.println("Source commit: "+BuildConfig.SOURCE_COMMIT);
                    report.println("Host Android: "+Build.VERSION.RELEASE+" / API "+Build.VERSION.SDK_INT);
                    report.println("Transport: direct TCP using shared public LegacyAdb");
                    report.println("Requested transfers: "+Arrays.toString(sizes)+" MiB; 100 sequential commands");
                    report.println("Legacy SYNC maximum frame: "+frameLimit+" bytes including header; stop after first transfer failure.");
                    report.println();
                    report.flush();
                    try {
                        File dir=new File(getFilesDir(),"qualification-keys");
                        if(!dir.isDirectory()&&!dir.mkdirs())throw new IOException("Key directory unavailable");
                        File priv=new File(dir,"adbkey"), pub=new File(dir,"adbkey.pub");
                        if(!priv.exists()&&!pub.exists())AdbKeyPair.Companion.generate(priv,pub);
                        if(!priv.isFile()||!pub.isFile())throw new IOException("Incomplete key pair");
                        AdbKeyPair key=AdbKeyPair.Companion.read(priv,pub);
                        result=new AndroidQualification(target,number,key,offer,expected,report,
                                getCacheDir(),this::append,frameLimit).run(sizes,100);
                    }catch(Exception|LinkageError|AssertionError e){
                        android.util.Log.e("LegacyAdbTester","Qualification aborted",e);
                        report.println("Result: FAIL (setup/runtime: "+e.getClass().getSimpleName()+")");
                        append("FAIL: "+e.getClass().getSimpleName());
                    }
                    report.flush();
                    if(report.checkError())result=1;
                }
            }catch(Exception e){
                android.util.Log.e("LegacyAdbTester","Report failure",e);
                append("Report failure: "+e.getClass().getSimpleName());
                result=1;
            }finally{
                File saved=resultFile; int finalResult=result;
                ACTIVE.set(false);
                runOnUiThread(()->{
                    lastReport=saved;
                    if(saved!=null)try{output.setText(readReport(saved));}catch(IOException ignored){}
                    status.setText(finalResult==0?"PASS — qualification completed":"FAIL — inspect report");
                    getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                    setBusy(false);
                });
            }
        },"android-hardware-qualification").start();
    }

    private void beginResumeTest() {
        if (!ACTIVE.compareAndSet(false,true)) return;
        lastReport=null; displayed.setLength(0); output.setText("");
        setBusy(true);
        status.setText("Running local resume qualification — no ADB or network changes.");
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        new Thread(() -> {
            File saved=null;
            boolean passed=false;
            try {
                File reports=new File(getFilesDir(),"reports");
                if(!reports.isDirectory()&&!reports.mkdirs()) throw new IOException("Report folder unavailable");
                saved=new File(reports,"resume-report-"+System.currentTimeMillis()+"-"+UUID.randomUUID()+".md");
                try(PrintWriter report=new PrintWriter(new OutputStreamWriter(new FileOutputStream(saved),"UTF-8"))) {
                    report.println("# Touchbud local resume qualification");
                    report.println("Source commit: "+BuildConfig.SOURCE_COMMIT);
                    report.println("Host Android: "+Build.VERSION.RELEASE+" / API "+Build.VERSION.SDK_INT);
                    report.println("Local private filesystem; simulated disconnect, not native ADB resume.");
                    try {
                        ResumeQualification.run(getCacheDir(), line -> { report.println(line); report.flush(); append(line); });
                        report.println("Result: PASS");
                        passed=true;
                    } catch(Exception|LinkageError|AssertionError e) {
                        android.util.Log.e("LegacyAdbTester","Resume qualification failed",e);
                        report.println("Result: FAIL ("+e.getClass().getSimpleName()+")");
                    }
                    report.flush();
                    if(report.checkError()) passed=false;
                }
            } catch(Exception e) { append("Report failure: "+e.getClass().getSimpleName()); }
            finally {
                File result=saved; boolean success=passed;
                ACTIVE.set(false);
                runOnUiThread(() -> {
                    lastReport=result;
                    if(result!=null)try{output.setText(readReport(result));}catch(IOException ignored){}
                    status.setText(success?"PASS — local resume qualification":"FAIL — inspect local resume report");
                    getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                    setBusy(false);
                });
            }
        },"android-resume-qualification").start();
    }

    private void append(String line){
        runOnUiThread(()->{
            displayed.append(line).append('\n');
            output.setText(displayed.toString());
            scroll.post(()->scroll.fullScroll(ScrollView.FOCUS_DOWN));
        });
    }

    private void setBusy(boolean busy){
        host.setEnabled(!busy);port.setEnabled(!busy);model.setEnabled(!busy);
        allowKey.setEnabled(!busy);large.setEnabled(!busy);frameProfile.setEnabled(!busy);start.setEnabled(!busy);resumeTest.setEnabled(!busy);
        export.setEnabled(!busy&&lastReport!=null);share.setEnabled(!busy&&lastReport!=null);
    }

    private void toast(String message){Toast.makeText(this,message,Toast.LENGTH_LONG).show();}
    private static String readReport(File file)throws IOException{
        ByteArrayOutputStream data=new ByteArrayOutputStream();
        try(InputStream in=new FileInputStream(file)){
            byte[] buffer=new byte[8192];
            for(int n;(n=in.read(buffer))!=-1;)data.write(buffer,0,n);
        }
        return data.toString("UTF-8");
    }

    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(request==EXPORT&&result==RESULT_OK&&data!=null&&data.getData()!=null&&lastReport!=null){
            try(InputStream in=new FileInputStream(lastReport);
                OutputStream out=getContentResolver().openOutputStream(data.getData())){
                if(out==null)throw new IOException("Destination unavailable");
                byte[] buffer=new byte[8192];for(int n;(n=in.read(buffer))!=-1;)out.write(buffer,0,n);
                toast("Report exported");
            }catch(IOException e){toast("Export failed");}
        }
    }

    @Override public void onBackPressed(){
        if(ACTIVE.get())toast("A qualification is running. Leave the app open until it finishes.");
        else super.onBackPressed();
    }
}
