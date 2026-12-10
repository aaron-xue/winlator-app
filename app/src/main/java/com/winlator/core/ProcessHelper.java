package com.winlator.core;

import android.os.Process;
import android.system.Os;
import android.system.OsConstants;

import androidx.annotation.NonNull;

import com.winlator.MainActivity;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Scanner;
import java.util.concurrent.Executors;
import java.util.regex.Pattern;

public abstract class ProcessHelper {
    public enum PState {RUNNING, SLEEPING, WAITING, ZOMBIE, STOPPED, DEAD, OTHER}
    private static final ArrayList<Callback<String>> debugCallbacks = new ArrayList<>();

    static {
        System.loadLibrary("winlator");
    }

    public static class PStat {
        public int pid = 0;
        public String name = "";
        public String shortName = "";
        public PState state = PState.OTHER;
        public int parentPID = 0;
        public boolean guestProcess = false;

        @NonNull
        @Override
        public String toString() {
            return pid+" "+name+" "+state+" "+parentPID+" "+guestProcess;
        }
    }

    // 逐线程发送信号（tgkill 系统调用，仅命中指定 tid）
    public static native int tgkill(int tgid, int tid, int signal);

    public static void suspendProcess(int pid) {
        for (int tid : getProcessThreads(pid)) tgkill(pid, tid, OsConstants.SIGSTOP);
    }

    public static void resumeProcess(int pid) {
        for (int tid : getProcessThreads(pid)) tgkill(pid, tid, OsConstants.SIGCONT);
    }

    public static void killProcess(int pid) {
        Process.sendSignal(pid, OsConstants.SIGKILL);
    }

    // 枚举 /proc/<pid>/task 下的所有线程 tid
    public static List<Integer> getProcessThreads(int pid) {
        File taskDir = new File("/proc/" + pid + "/task");
        String[] names = taskDir.list();
        if (names == null) return Collections.emptyList();

        ArrayList<Integer> result = new ArrayList<>();
        for (String name : names) {
            try {
                result.add(Integer.parseInt(name));
            }
            catch (NumberFormatException e) {}
        }
        return result;
    }

    // 判断进程是否所有线程都处于 STOPPED（T/t）状态
    public static boolean isProcessStopped(int pid) {
        List<Integer> tids = getProcessThreads(pid);
        if (tids.isEmpty()) return false;
        for (int tid : tids) {
            char state = readThreadState(pid, tid);
            if (state != 'T' && state != 't') return false;
        }
        return true;
    }

    private static char readThreadState(int pid, int tid) {
        try (Scanner scanner = new Scanner(new FileInputStream("/proc/" + pid + "/task/" + tid + "/stat"))) {
            scanner.useDelimiter("\\A");
            String content = scanner.hasNext() ? scanner.next() : "";
            int idx = content.indexOf(") ");
            return (idx >= 0 && idx + 2 < content.length()) ? content.charAt(idx + 2) : '?';
        }
        catch (Exception e) {
            return '?';
        }
    }

    public static int exec(String command) {
        return exec(command, null);
    }

    public static int exec(String command, EnvVars envVars) {
        return exec(command, envVars, null);
    }

    public static int exec(String command, EnvVars envVars, File workingDir) {
        return exec(command, envVars, workingDir, null);
    }

    public static int exec(String command, EnvVars envVars, File workingDir, Callback<Integer> terminationCallback) {
        int pid = -1;
        try {
            ProcessBuilder processBuilder = (new ProcessBuilder(splitCommand(command))).directory(workingDir);
            if (debugCallbacks.isEmpty()) processBuilder.redirectOutput(new File("/dev/null")).redirectErrorStream(true);

            Map<String, String> environment = processBuilder.environment();
            for (String name : envVars) environment.put(name, envVars.get(name));

            java.lang.Process process = processBuilder.start();
            Field pidField = process.getClass().getDeclaredField("pid");
            pidField.setAccessible(true);
            pid = pidField.getInt(process);
            pidField.setAccessible(false);

            if (!debugCallbacks.isEmpty()) {
                createDebugThread(process.getInputStream());
                createDebugThread(process.getErrorStream());
            }

            if (terminationCallback != null) createWaitForThread(process, terminationCallback);
        }
        catch (Exception e) {}
        return pid;
    }

    private static void createDebugThread(final InputStream inputStream) {
        Executors.newSingleThreadExecutor().execute(() -> {
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(inputStream))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    synchronized (debugCallbacks) {
                        if (!debugCallbacks.isEmpty()) {
                            for (Callback<String> callback : debugCallbacks) callback.call(line);
                        }
                        else if (MainActivity.DEBUG_MODE) System.out.println(line);
                    }
                }
            }
            catch (IOException e) {}
        });
    }

    private static void createWaitForThread(java.lang.Process process, final Callback<Integer> terminationCallback) {
        Executors.newSingleThreadExecutor().execute(() -> {
            try {
                int status = process.waitFor();
                terminationCallback.call(status);
            }
            catch (InterruptedException e) {}
        });
    }

    public static void removeAllDebugCallbacks() {
        synchronized (debugCallbacks) {
            debugCallbacks.clear();
        }
    }

    public static void addDebugCallback(Callback<String> callback) {
        synchronized (debugCallbacks) {
            if (!debugCallbacks.contains(callback)) debugCallbacks.add(callback);
        }
    }

    public static void removeDebugCallback(Callback<String> callback) {
        synchronized (debugCallbacks) {
            debugCallbacks.remove(callback);
        }
    }

    public static String[] splitCommand(String command) {
        ArrayList<String> result = new ArrayList<>();
        boolean startedQuotes = false;
        String value = "";
        char currChar, nextChar;
        for (int i = 0, count = command.length(); i < count; i++) {
            currChar = command.charAt(i);

            if (startedQuotes) {
                if (currChar == '"') {
                    startedQuotes = false;
                    if (!value.isEmpty()) {
                        value += '"';
                        result.add(value);
                        value = "";
                    }
                }
                else value += currChar;
            }
            else if (currChar == '"') {
                startedQuotes = true;
                value += '"';
            }
            else {
                nextChar = i < count-1 ? command.charAt(i+1) : '\0';
                if (currChar == ' ' || (currChar == '\\' && nextChar == ' ')) {
                    if (currChar == '\\') {
                        value += ' ';
                        i++;
                    }
                    else if (!value.isEmpty()) {
                        result.add(value);
                        value = "";
                    }
                }
                else {
                    value += currChar;
                    if (i == count-1) {
                        result.add(value);
                        value = "";
                    }
                }
            }
        }

        return result.toArray(new String[0]);
    }

    public static String getAffinityMaskAsHexString(String cpuList) {
        String[] values = cpuList.split(",");
        int affinityMask = 0;
        for (String value : values) {
            byte index = Byte.parseByte(value);
            affinityMask |= (int)Math.pow(2, index);
        }
        return Integer.toHexString(affinityMask);
    }

    public static int getAffinityMask(String cpuList) {
        if (cpuList == null || cpuList.isEmpty()) return 0;
        String[] values = cpuList.split(",");
        int affinityMask = 0;
        for (String value : values) {
            byte index = Byte.parseByte(value);
            affinityMask |= (int)Math.pow(2, index);
        }
        return affinityMask;
    }

    public static int getAffinityMask(boolean[] cpuList) {
        int affinityMask = 0;
        for (int i = 0; i < cpuList.length; i++) {
            if (cpuList[i]) affinityMask |= (int)Math.pow(2, i);
        }
        return affinityMask;
    }

    public static int getAffinityMask(int from, int to) {
        int affinityMask = 0;
        for (int i = from; i < to; i++) affinityMask |= (int)Math.pow(2, i);
        return affinityMask;
    }

    public static long getMemoryUsage(int pid) {
        try (Scanner scanner = new Scanner(new FileInputStream("/proc/"+pid+"/statm"))) {
            byte index = 0;
            long vmSize = 0;
            long resident = 0;

            while (scanner.hasNext() && index < 2) {
                byte column = index++;
                if (column == 0) {
                    vmSize = scanner.nextLong();
                }
                else resident = scanner.nextLong();
            }

            return (resident * Os.sysconf(OsConstants._SC_PAGESIZE));
        }
        catch (Exception e) {
            return 0;
        }
    }

    public static String getProcessName(int pid) {
        try (BufferedReader reader = new BufferedReader(new FileReader("/proc/"+pid+"/cmdline"))) {
            StringBuilder result = new StringBuilder();
            int chr;
            while ((chr = reader.read()) != -1 && chr != 0) {
                result.append((char)chr);
            }
            return result.length() > 0 && result.charAt(0) == '/' ? FileUtils.getName(result.toString()) : result.toString();
        }
        catch (IOException e) {
            return "";
        }
    }

    public static List<String> getProcessCmdLine(int pid) {
        try (BufferedReader reader = new BufferedReader(new FileReader("/proc/"+pid+"/cmdline"))) {
            StringBuilder sb = new StringBuilder();
            ArrayList<String> result = new ArrayList<>();

            int charsRead;
            char[] chars = new char[64];
            while ((charsRead = reader.read(chars)) != -1) {
                for (int i = 0; i < charsRead; i++) {
                    if (chars[i] == '\0') {
                        if (sb.length() == 0) break;
                        result.add(sb.toString());
                        sb = new StringBuilder();
                    }
                    else sb.append(chars[i]);
                }
            }
            return result;
        }
        catch (IOException e) {
            return Collections.emptyList();
        }
    }

    public static List<PStat> getChildProcesses() {
        File procFile = new File("/proc");
        String[] pids = procFile.list((file, name) -> (new File(file, name)).isDirectory() && name.matches("[0-9]+"));
        if (pids == null) return Collections.emptyList();
        ArrayList<PStat> result = new ArrayList<>();
        int parentPID = Os.getpid();

        for (String pid : pids) {
            try (Scanner scanner = new Scanner(new FileInputStream("/proc/"+pid+"/stat"))) {
                PStat pstat = new PStat();
                int index = 0;

                while (scanner.hasNext() && index < 4) {
                    switch (index++) {
                        case 0:
                            pstat.pid = scanner.nextInt();
                            break;
                        case 1:
                            Pattern oldDelimiter = scanner.delimiter();
                            scanner.useDelimiter("\\)");
                            pstat.shortName = scanner.hasNext() ? scanner.next().substring(2) : "";
                            scanner.useDelimiter(oldDelimiter);
                            if (scanner.hasNext()) scanner.next();
                            break;
                        case 2: {
                            switch (scanner.next()) {
                                case "R":
                                    pstat.state = PState.RUNNING;
                                    break;
                                case "S":
                                    pstat.state = PState.SLEEPING;
                                    break;
                                case "D":
                                    pstat.state = PState.WAITING;
                                    break;
                                case "Z":
                                    pstat.state = PState.ZOMBIE;
                                    break;
                                case "T":
                                    pstat.state = PState.STOPPED;
                                    break;
                                case "X":
                                    pstat.state = PState.DEAD;
                                    break;
                            }
                            break;
                        }
                        case 3:
                            pstat.parentPID = scanner.nextInt();
                            break;
                    }
                }

                if (pstat.parentPID == parentPID || pstat.pid > parentPID) {
                    pstat.name = getProcessName(pstat.pid);
                    if (pstat.name.isEmpty()) pstat.name = pstat.shortName;
                    pstat.guestProcess = pstat.name.contains("wine") || pstat.name.contains(".exe");
                    result.add(pstat);
                }
            }
            catch (Exception e) {
                return Collections.emptyList();
            }
        }

        return result;
    }

    private static PStat readPStat(String pidStr) {
        try (Scanner scanner = new Scanner(new FileInputStream("/proc/"+pidStr+"/stat"))) {
            PStat pstat = new PStat();
            int index = 0;

            while (scanner.hasNext() && index < 4) {
                switch (index++) {
                    case 0:
                        pstat.pid = scanner.nextInt();
                        break;
                    case 1:
                        Pattern oldDelimiter = scanner.delimiter();
                        scanner.useDelimiter("\\)");
                        pstat.shortName = scanner.hasNext() ? scanner.next().substring(2) : "";
                        scanner.useDelimiter(oldDelimiter);
                        if (scanner.hasNext()) scanner.next();
                        break;
                    case 2:
                        switch (scanner.next()) {
                            case "R": pstat.state = PState.RUNNING; break;
                            case "S": pstat.state = PState.SLEEPING; break;
                            case "D": pstat.state = PState.WAITING; break;
                            case "Z": pstat.state = PState.ZOMBIE; break;
                            case "T":
                            case "t": pstat.state = PState.STOPPED; break;
                            case "X": pstat.state = PState.DEAD; break;
                        }
                        break;
                    case 3:
                        pstat.parentPID = scanner.nextInt();
                        break;
                }
            }
            return pstat;
        }
        catch (Exception e) {
            return null;
        }
    }

    public static List<PStat> getProcessTree(int rootPid) {
        File procFile = new File("/proc");
        String[] pids = procFile.list((file, name) -> (new File(file, name)).isDirectory() && name.matches("[0-9]+"));
        if (pids == null) return Collections.emptyList();

        Map<Integer, PStat> byPid = new HashMap<>();
        Map<Integer, List<Integer>> childrenByParent = new HashMap<>();

        for (String pidStr : pids) {
            PStat pstat = readPStat(pidStr);
            if (pstat == null) continue;
            byPid.put(pstat.pid, pstat);

            List<Integer> children = childrenByParent.get(pstat.parentPID);
            if (children == null) {
                children = new ArrayList<>();
                childrenByParent.put(pstat.parentPID, children);
            }
            children.add(pstat.pid);
        }

        ArrayList<PStat> result = new ArrayList<>();
        if (!byPid.containsKey(rootPid)) return result;

        ArrayList<Integer> queue = new ArrayList<>();
        queue.add(rootPid);

        while (!queue.isEmpty()) {
            int currentPid = queue.remove(0);
            PStat pstat = byPid.get(currentPid);
            if (pstat == null) continue;

            pstat.name = getProcessName(pstat.pid);
            if (pstat.name.isEmpty()) pstat.name = pstat.shortName;
            pstat.guestProcess = pstat.name.contains("wine") || pstat.name.contains(".exe");
            result.add(pstat);

            List<Integer> children = childrenByParent.get(currentPid);
            if (children != null) queue.addAll(children);
        }

        return result;
    }

    // 扫描 /proc 顶层，返回所有疑似 guest（wine/box64）的进程，含真实 ppid。
    // 用于兜底枚举：进程树遍历在 box64 的 CLONE_PARENT 等异常 ppid 关系下会漏进程。
    public static List<PStat> getGuestProcesses() {
        File procFile = new File("/proc");
        String[] pids = procFile.list((file, name) -> (new File(file, name)).isDirectory() && name.matches("[0-9]+"));
        if (pids == null) return Collections.emptyList();

        ArrayList<PStat> result = new ArrayList<>();
        for (String pidStr : pids) {
            PStat pstat = readPStat(pidStr);
            if (pstat == null) continue;
            pstat.name = getProcessName(pstat.pid);
            if (pstat.name.isEmpty()) pstat.name = pstat.shortName;
            pstat.guestProcess = pstat.name.contains("wine") || pstat.name.contains(".exe") || pstat.name.contains("box64");
            if (pstat.guestProcess) result.add(pstat);
        }
        return result;
    }
}