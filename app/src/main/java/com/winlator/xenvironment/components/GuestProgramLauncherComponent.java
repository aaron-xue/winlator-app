package com.winlator.xenvironment.components;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Process;
import android.util.Log;

import com.winlator.core.MmkvPreferences;

import com.winlator.box64.Box64Preset;
import com.winlator.box64.Box64PresetManager;
import com.winlator.core.Callback;
import com.winlator.core.DefaultVersion;
import com.winlator.core.EnvVars;
import com.winlator.core.FileUtils;
import com.winlator.core.GeneralComponents;
import com.winlator.core.LocaleHelper;
import com.winlator.core.ProcessHelper;
import com.winlator.widget.LogView;
import com.winlator.winhandler.FakeInputWriter;
import com.winlator.xconnector.UnixSocketConfig;
import com.winlator.xenvironment.EnvironmentComponent;
import com.winlator.xenvironment.RootFS;

import java.io.File;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class GuestProgramLauncherComponent extends EnvironmentComponent {
    private String guestExecutable;
    private static int pid = -1;
    private EnvVars envVars;
    private String box64Preset = Box64Preset.CONSERVATIVE;
    private Callback<Integer> terminationCallback;
    private static final Object lock = new Object();

    @Override
    public void start() {
        synchronized (lock) {
            stop();
            extractBox64File();
            copyDefaultBox64RCFile();
            pid = execGuestProgram();
        }
    }

    @Override
    public void stop() {
        synchronized (lock) {
            if (pid != -1) {
                Process.killProcess(pid);
                pid = -1;
            }
        }
    }

    public static int getPid() {
        synchronized (lock) {
            return pid;
        }
    }

    public Callback<Integer> getTerminationCallback() {
        return terminationCallback;
    }

    public void setTerminationCallback(Callback<Integer> terminationCallback) {
        this.terminationCallback = terminationCallback;
    }

    public String getGuestExecutable() {
        return guestExecutable;
    }

    public void setGuestExecutable(String guestExecutable) {
        this.guestExecutable = guestExecutable;
    }

    public EnvVars getEnvVars() {
        return envVars;
    }

    public void setEnvVars(EnvVars envVars) {
        this.envVars = envVars;
    }

    public String getBox64Preset() {
        return box64Preset;
    }

    public void setBox64Preset(String box64Preset) {
        this.box64Preset = box64Preset;
    }

    private int execGuestProgram() {
        RootFS rootFS = environment.getRootFS();
        File rootDir = rootFS.getRootDir();

        EnvVars envVars = new EnvVars();
        addBox64EnvVars(envVars);
        LocaleHelper.setEnvVars(envVars);

        envVars.put("HOME", rootDir+RootFS.HOME_PATH);
        envVars.put("USER", RootFS.USER);
        envVars.put("TMPDIR", rootDir+"/tmp");
        envVars.put("DISPLAY", ":0");
        envVars.put("PATH", rootDir+rootFS.getWinePath()+"/bin:"+rootDir+"/usr/local/bin:"+rootDir+"/usr/bin");
        envVars.put("LD_LIBRARY_PATH", rootFS.getLibDir().getPath());
        envVars.put("BOX64_LD_LIBRARY_PATH", rootDir+"/lib/x86_64-linux-gnu");
        envVars.put("ANDROID_SYSVSHM_SERVER", rootDir+UnixSocketConfig.SYSVSHM_SERVER_PATH);

        if (this.envVars != null) envVars.putAll(this.envVars);

        File shmDir = new File(rootDir, "/tmp/shm");
        if (!shmDir.isDirectory()) shmDir.mkdirs();

        setupFakeInput(rootFS, envVars);

        String command = rootDir+"/usr/local/bin/box64 "+guestExecutable;

        return ProcessHelper.exec(command, envVars, rootDir, (status) -> {
            synchronized (lock) {
                pid = -1;
            }
            if (terminationCallback != null) terminationCallback.call(status);
        });
    }

    private void extractBox64File() {
        Context context = environment.getContext();
        SharedPreferences preferences = MmkvPreferences.getDefault();
        String box64Version = preferences.getString("box64_version", DefaultVersion.BOX64);
        String currentBox64Version = preferences.getString("current_box64_version", "");

        if (!box64Version.equals(currentBox64Version)) {
            GeneralComponents.extractFile(GeneralComponents.Type.BOX64, context, box64Version, DefaultVersion.BOX64);
            preferences.edit().putString("current_box64_version", box64Version).apply();
        }
    }

    private void copyDefaultBox64RCFile() {
        Context context = environment.getContext();
        RootFS rootFS = environment.getRootFS();
        FileUtils.copy(context, "box64/default.box64rc", new File(rootFS.getRootDir(), "/etc/config.box64rc"));
    }

    private void setupFakeInput(RootFS rootFS, EnvVars envVars) {
        // libfakeinput.so must be a glibc aarch64 shared object: it is LD_PRELOAD'd
        // into box64, which runs under glibc (ld-linux-aarch64.so.1). It ships
        // inside the rootfs next to box64 and must NOT be replaced by the NDK/bionic
        // copy from the APK's nativeLibraryDir (the glibc loader would reject it).
        File dstLib = new File(rootFS.getLibDir(), "libfakeinput.so");
        if (dstLib.isFile()) FileUtils.chmod(dstLib, 0755);

        File fakeInputDir = new File(rootFS.getRootDir(), "/dev/input");
        if (!fakeInputDir.isDirectory()) fakeInputDir.mkdirs();

        String ringEnv = FakeInputWriter.getRingEnv(fakeInputDir);

        envVars.put("FAKE_EVDEV_DIR", fakeInputDir.getPath());
        envVars.put("FAKE_EVDEV_MEMFD_PATHS", ringEnv);
        envVars.put("FAKE_EVDEV_VIBRATION", "1");
        envVars.put("FAKE_EVDEV_LOG", "1");
        envVars.put("LD_PRELOAD", dstLib.getPath());
    }

    private void addBox64EnvVars(EnvVars envVars) {
        Context context = environment.getContext();
        RootFS rootFS = environment.getRootFS();
        SharedPreferences preferences = MmkvPreferences.getDefault();
        int box64Logs = preferences.getInt("box64_logs", 0);
        boolean saveToFile = preferences.getBoolean("save_logs_to_file", false);

        envVars.put("BOX64_NOBANNER", box64Logs >= 1 ? "0" : "1");
        envVars.put("BOX64_DYNAREC", "1");
        envVars.put("BOX64_DYNACACHE", "0");
        envVars.put("BOX64_DYNAREC_NOHOSTEXT", "lrcpc2");

        if (box64Logs >= 1) {
            envVars.put("BOX64_LOG", "1");
            envVars.put("BOX64_DYNAREC_MISSING", "1");

            if (box64Logs == 2) {
                envVars.put("BOX64_SHOWSEGV", "1");
                envVars.put("BOX64_DLSYM_ERROR", "1");
                envVars.put("BOX64_TRACE_FILE", "stderr");

                if (saveToFile) {
                    File parent = (new File(preferences.getString("log_file", LogView.getLogFile().getPath()))).getParentFile();
                    if (parent != null && parent.isDirectory()) {
                        File traceDir = new File(parent, "trace");
                        if (!traceDir.isDirectory()) traceDir.mkdirs();
                        FileUtils.clear(traceDir);

                        envVars.put("BOX64_TRACE_FILE", traceDir+"/box64-%pid.txt");
                        // libfakeinput 的日志走 FAKE_EVDEV_LOG_FILE（追加写），与 box64 trace 同目录，
                        // 便于随 trace.zip 一起收集，确认宿主侧 glibc loader 是否真正加载了 shim。
                        envVars.put("FAKE_EVDEV_LOG_FILE", traceDir+"/fakeinput-%pid.txt");
                    }
                }
            }
        }

        envVars.putAll(Box64PresetManager.getEnvVars(context, box64Preset));

        File box64RCFile = new File(rootFS.getRootDir(), "/etc/config.box64rc");
        envVars.put("BOX64_RCFILE", box64RCFile.getPath());
    }

    @Override
    public void onPause() {
        synchronized (lock) {
            if (pid != -1) {
                Log.d("WinlatorSuspend", "onPause: freezing tree of pid="+pid);
                suspendProcessTree(pid);
            }
        }
    }

    @Override
    public void onResume() {
        synchronized (lock) {
            if (pid != -1) {
                Log.d("WinlatorSuspend", "onResume: resuming tree of pid="+pid);
                resumeProcessTree(pid);
            }
        }
    }

    // 冻结整棵进程树（含 box64 根进程）。
    // box64 及其 wine 子进程的 ppid 关系可能异常（CLONE_PARENT 或 reparent 到 init），
    // 进程树遍历会漏进程，因此额外按名称过滤（wine/.exe/box64）兜底，两者合并去重。
    // 逐线程 tgkill + 状态确认重试：枚举线程列表后、信号送达前，某线程可能 fork 出新线程导致漏冻，
    // 因此每轮冻结后重新读线程状态，对仍非 STOPPED 的进程重试，最多 MAX_FREEZE_ATTEMPTS 轮。
    private static final int MAX_FREEZE_ATTEMPTS = 3;

    private static void suspendProcessTree(int rootPid) {
        int appPid = Process.myPid();

        // 先冻结 box64 根进程，阻止其继续 fork 新进程
        ProcessHelper.suspendProcess(rootPid);

        List<ProcessHelper.PStat> guests = new ArrayList<>();
        for (int attempt = 0; attempt < MAX_FREEZE_ATTEMPTS; attempt++) {
            guests = collectGuestProcesses(appPid);
            if (guests.isEmpty()) return;

            boolean allStopped = true;
            for (ProcessHelper.PStat p : guests) {
                if (!ProcessHelper.isProcessStopped(p.pid)) {
                    ProcessHelper.suspendProcess(p.pid);
                    allStopped = false;
                }
            }

            // 全部已停且枚举稳定（无冻结瞬间新 fork 的进程）才结束
            if (allStopped && collectGuestProcesses(appPid).size() == guests.size()) break;
        }

        StringBuilder sb = new StringBuilder();
        for (ProcessHelper.PStat p : guests) sb.append(p.pid).append(":").append(p.state).append(" ");
        Log.d("WinlatorSuspend", "suspendProcessTree: count="+guests.size()+" -> "+sb);
    }

    // 恢复整棵进程树（先子后根，避免根进程先运行后与仍冻结的子进程通信超时）
    private static void resumeProcessTree(int rootPid) {
        int appPid = Process.myPid();
        List<ProcessHelper.PStat> guests = collectGuestProcesses(appPid);

        for (int i = guests.size()-1; i >= 0; i--) {
            ProcessHelper.PStat p = guests.get(i);
            if (p.pid == rootPid) continue;
            if (p.state == ProcessHelper.PState.STOPPED) {
                ProcessHelper.resumeProcess(p.pid);
            }
        }
        for (ProcessHelper.PStat p : guests) {
            if (p.pid == rootPid && p.state == ProcessHelper.PState.STOPPED) {
                ProcessHelper.resumeProcess(p.pid);
                break;
            }
        }

        StringBuilder sb = new StringBuilder();
        for (ProcessHelper.PStat p : guests) sb.append(p.pid).append(":").append(p.state).append(" ");
        Log.d("WinlatorSuspend", "resumeProcessTree: count="+guests.size()+" -> "+sb);
    }

    // 合并「进程树遍历」与「名称过滤」两种枚举结果，去重后返回
    private static List<ProcessHelper.PStat> collectGuestProcesses(int appPid) {
        Map<Integer, ProcessHelper.PStat> merged = new LinkedHashMap<>();

        for (ProcessHelper.PStat p : ProcessHelper.getProcessTree(appPid)) {
            if (p.pid != appPid) merged.put(p.pid, p);
        }

        for (ProcessHelper.PStat p : ProcessHelper.getGuestProcesses()) {
            if (!merged.containsKey(p.pid)) merged.put(p.pid, p);
        }

        return new ArrayList<>(merged.values());
    }
}