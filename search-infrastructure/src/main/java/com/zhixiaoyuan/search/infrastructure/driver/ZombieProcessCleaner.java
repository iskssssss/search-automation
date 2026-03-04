package com.zhixiaoyuan.search.infrastructure.driver;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 僵尸进程清理器
 * 
 * 设计特性 3：反爬对抗 - 僵尸进程清理
 * 
 * 功能：
 * - 定期扫描并清理孤儿 chromedriver/geckodriver 进程
 * - 防止进程泄漏导致的资源耗尽
 * - 支持 Unix/Linux 和 Windows 系统
 * 
 * 清理策略：
 * - 每 5 分钟执行一次扫描（可配置）
 * - 识别运行时间超过阈值的僵尸进程（默认 1 小时）
 * - 使用 OS 命令强制杀死僵尸进程
 * 
 * 需求：3.2, 设计特性 3
 * 模块：search-infrastructure
 * 
 * @author Selenium Search Automation Team
 */
@Component
public class ZombieProcessCleaner implements ApplicationRunner, DisposableBean {
    
    private static final Logger logger = LoggerFactory.getLogger(ZombieProcessCleaner.class);
    
    /**
     * 是否启用僵尸进程清理
     */
    @Value("${search.automation.webDriver.enableZombieProcessCleaner:true}")
    private boolean enabled;
    
    /**
     * 清理间隔时间（毫秒）
     * 默认 5 分钟 = 300000 毫秒
     */
    @Value("${search.automation.webDriver.zombieProcessCleanerIntervalMs:300000}")
    private long cleaningIntervalMs;
    
    /**
     * 僵尸进程判定阈值（秒）
     * 默认 1 小时 = 3600 秒
     */
    @Value("${search.automation.webDriver.zombieProcessThresholdSeconds:3600}")
    private long zombieThresholdSeconds;
    
    /**
     * 清理器运行状态
     */
    private final AtomicBoolean running = new AtomicBoolean(false);
    
    /**
     * 操作系统类型
     */
    private final String osName;
    
    /**
     * 构造函数
     */
    public ZombieProcessCleaner() {
        this.osName = System.getProperty("os.name").toLowerCase();
        logger.info("ZombieProcessCleaner 初始化，操作系统: {}", osName);
    }
    
    /**
     * 定时清理任务
     * 
     * 使用 @Scheduled 注解配置定时执行
     * fixedDelayString 从配置文件读取间隔时间
     * initialDelay 延迟 1 分钟后首次执行，避免启动时立即执行
     */
    @Scheduled(
        fixedDelayString = "${search.automation.webDriver.zombieProcessCleanerIntervalMs:300000}",
        initialDelay = 60000
    )
    public void cleanZombieProcesses() {
        if (!enabled || !running.get()) {
            return;
        }
        
        try {
            logger.debug("开始扫描僵尸进程...");
            
            int cleanedCount = 0;
            
            if (isUnixLike()) {
                cleanedCount = cleanUnixZombieProcesses();
            } else if (isWindows()) {
                cleanedCount = cleanWindowsZombieProcesses();
            } else {
                logger.warn("不支持的操作系统: {}", osName);
                return;
            }
            
            if (cleanedCount > 0) {
                logger.info("僵尸进程清理完成，共清理 {} 个进程", cleanedCount);
            } else {
                logger.debug("未发现僵尸进程");
            }
            
        } catch (Exception e) {
            logger.error("僵尸进程清理失败", e);
        }
    }
    
    /**
     * 清理 Unix/Linux 系统的僵尸进程
     * 
     * 实现步骤：
     * 1. 使用 pgrep -f chromedriver 查找所有 chromedriver 进程
     * 2. 使用 ps -p <pid> -o etime= 获取每个进程的运行时间
     * 3. 解析运行时间格式（支持 "HH:MM:SS" 和 "DD-HH:MM:SS"）
     * 4. 判断是否为僵尸进程（运行时间 > 阈值）
     * 5. 使用 kill -9 <pid> 强制杀死僵尸进程
     * 
     * 需求：3.2, 设计特性 3
     * 
     * @return 清理的进程数量
     */
    private int cleanUnixZombieProcesses() {
        int cleanedCount = 0;
        
        try {
            // 1. 查找所有 chromedriver 进程
            List<String> pids = findChromedriverProcesses();
            
            if (pids.isEmpty()) {
                logger.debug("未发现 chromedriver 进程");
                return 0;
            }
            
            logger.debug("发现 {} 个 chromedriver 进程", pids.size());
            
            // 2. 检查每个进程的运行时间
            for (String pid : pids) {
                try {
                    long elapsedSeconds = getProcessElapsedTime(pid);
                    
                    // 3. 判断是否为僵尸进程
                    if (elapsedSeconds > zombieThresholdSeconds) {
                        logger.warn("发现僵尸进程 PID={}, 运行时间={} 秒 (阈值={} 秒)", 
                                    pid, elapsedSeconds, zombieThresholdSeconds);
                        
                        // 4. 强制杀死僵尸进程
                        if (killProcess(pid)) {
                            cleanedCount++;
                            logger.info("成功清理僵尸进程 PID={}", pid);
                        } else {
                            logger.error("清理僵尸进程失败 PID={}", pid);
                        }
                    } else {
                        logger.debug("进程 PID={} 运行时间={} 秒，未超过阈值", pid, elapsedSeconds);
                    }
                    
                } catch (Exception e) {
                    logger.error("检查进程 PID={} 失败", pid, e);
                }
            }
            
        } catch (Exception e) {
            logger.error("Unix/Linux 僵尸进程清理失败", e);
        }
        
        return cleanedCount;
    }
    
    /**
     * 查找所有 chromedriver 进程
     * 
     * 使用 pgrep -f chromedriver 命令查找进程
     * 
     * @return 进程 PID 列表
     * @throws Exception 如果命令执行失败
     */
    private List<String> findChromedriverProcesses() throws Exception {
        List<String> pids = new ArrayList<>();
        
        // 执行 pgrep -f chromedriver
        Process process = Runtime.getRuntime().exec(new String[]{"pgrep", "-f", "chromedriver"});
        
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()))) {
            String line;
            while ((line = reader.readLine()) != null) {
                String pid = line.trim();
                if (!pid.isEmpty()) {
                    pids.add(pid);
                }
            }
        }
        
        // 等待命令执行完成
        int exitCode = process.waitFor();
        
        // pgrep 返回 0 表示找到进程，返回 1 表示未找到进程（这不是错误）
        if (exitCode != 0 && exitCode != 1) {
            logger.warn("pgrep 命令执行异常，退出码: {}", exitCode);
        }
        
        return pids;
    }
    
    /**
     * 获取进程的运行时间（秒）
     * 
     * 使用 ps -p <pid> -o etime= 命令获取运行时间
     * 
     * 支持的时间格式：
     * - "MM:SS" (分钟:秒)
     * - "HH:MM:SS" (小时:分钟:秒)
     * - "DD-HH:MM:SS" (天-小时:分钟:秒)
     * 
     * @param pid 进程 PID
     * @return 运行时间（秒）
     * @throws Exception 如果命令执行失败或解析失败
     */
    private long getProcessElapsedTime(String pid) throws Exception {
        // 执行 ps -p <pid> -o etime=
        Process process = Runtime.getRuntime().exec(new String[]{"ps", "-p", pid, "-o", "etime="});
        
        String elapsedTimeStr = null;
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()))) {
            elapsedTimeStr = reader.readLine();
        }
        
        int exitCode = process.waitFor();
        if (exitCode != 0) {
            throw new Exception("ps 命令执行失败，退出码: " + exitCode);
        }
        
        if (elapsedTimeStr == null || elapsedTimeStr.trim().isEmpty()) {
            throw new Exception("无法获取进程运行时间");
        }
        
        // 解析运行时间
        return parseElapsedTime(elapsedTimeStr.trim());
    }
    
    /**
     * 解析运行时间字符串为秒数
     * 
     * 支持的格式：
     * - "MM:SS" -> 分钟:秒
     * - "HH:MM:SS" -> 小时:分钟:秒
     * - "DD-HH:MM:SS" -> 天-小时:分钟:秒
     * 
     * 示例：
     * - "05:30" -> 330 秒 (5分30秒)
     * - "01:05:30" -> 3930 秒 (1小时5分30秒)
     * - "02-03:05:30" -> 183930 秒 (2天3小时5分30秒)
     * 
     * @param elapsedTimeStr 运行时间字符串
     * @return 运行时间（秒）
     * @throws Exception 如果格式不支持
     */
    private long parseElapsedTime(String elapsedTimeStr) throws Exception {
        // 格式 1: "DD-HH:MM:SS"
        Pattern patternDays = Pattern.compile("(\\d+)-(\\d+):(\\d+):(\\d+)");
        Matcher matcherDays = patternDays.matcher(elapsedTimeStr);
        
        if (matcherDays.matches()) {
            long days = Long.parseLong(matcherDays.group(1));
            long hours = Long.parseLong(matcherDays.group(2));
            long minutes = Long.parseLong(matcherDays.group(3));
            long seconds = Long.parseLong(matcherDays.group(4));
            
            return days * 86400 + hours * 3600 + minutes * 60 + seconds;
        }
        
        // 格式 2: "HH:MM:SS"
        Pattern patternHours = Pattern.compile("(\\d+):(\\d+):(\\d+)");
        Matcher matcherHours = patternHours.matcher(elapsedTimeStr);
        
        if (matcherHours.matches()) {
            long hours = Long.parseLong(matcherHours.group(1));
            long minutes = Long.parseLong(matcherHours.group(2));
            long seconds = Long.parseLong(matcherHours.group(3));
            
            return hours * 3600 + minutes * 60 + seconds;
        }
        
        // 格式 3: "MM:SS"
        Pattern patternMinutes = Pattern.compile("(\\d+):(\\d+)");
        Matcher matcherMinutes = patternMinutes.matcher(elapsedTimeStr);
        
        if (matcherMinutes.matches()) {
            long minutes = Long.parseLong(matcherMinutes.group(1));
            long seconds = Long.parseLong(matcherMinutes.group(2));
            
            return minutes * 60 + seconds;
        }
        
        throw new Exception("不支持的运行时间格式: " + elapsedTimeStr);
    }
    
    /**
     * 强制杀死进程
     * 
     * 使用 kill -9 <pid> 命令强制终止进程
     * 
     * @param pid 进程 PID
     * @return true 如果成功杀死进程
     */
    private boolean killProcess(String pid) {
        try {
            // 执行 kill -9 <pid>
            Process process = Runtime.getRuntime().exec(new String[]{"kill", "-9", pid});
            
            int exitCode = process.waitFor();
            
            if (exitCode == 0) {
                logger.info("成功杀死进程 PID={}", pid);
                return true;
            } else {
                logger.error("杀死进程失败 PID={}, 退出码: {}", pid, exitCode);
                return false;
            }
            
        } catch (Exception e) {
            logger.error("杀死进程失败 PID={}", pid, e);
            return false;
        }
    }
    
    /**
     * 清理 Windows 系统的僵尸进程
     * 
     * 实现步骤：
     * 1. 使用 tasklist /FI "IMAGENAME eq chromedriver.exe" /FO CSV /NH 查找进程
     * 2. 解析 CSV 输出获取 PID
     * 3. 使用 WMIC 获取进程创建时间
     * 4. 计算进程运行时间
     * 5. 判断是否为僵尸进程（运行时间 > 阈值）
     * 6. 使用 taskkill /F /PID <pid> 强制杀死进程
     * 
     * 需求：3.2, 设计特性 3
     * 
     * @return 清理的进程数量
     */
    private int cleanWindowsZombieProcesses() {
        int cleanedCount = 0;
        
        try {
            // 1. 查找所有 chromedriver.exe 进程
            List<WindowsProcessInfo> processes = findWindowsChromedriverProcesses();
            
            if (processes.isEmpty()) {
                logger.debug("未发现 chromedriver.exe 进程");
                return 0;
            }
            
            logger.debug("发现 {} 个 chromedriver.exe 进程", processes.size());
            
            // 2. 检查每个进程的运行时间
            for (WindowsProcessInfo processInfo : processes) {
                try {
                    long elapsedSeconds = getWindowsProcessElapsedTime(processInfo);
                    
                    // 3. 判断是否为僵尸进程
                    if (elapsedSeconds > zombieThresholdSeconds) {
                        logger.warn("发现僵尸进程 PID={}, 运行时间={} 秒 (阈值={} 秒)", 
                                    processInfo.pid, elapsedSeconds, zombieThresholdSeconds);
                        
                        // 4. 强制杀死僵尸进程
                        if (killWindowsProcess(processInfo.pid)) {
                            cleanedCount++;
                            logger.info("成功清理僵尸进程 PID={}", processInfo.pid);
                        } else {
                            logger.error("清理僵尸进程失败 PID={}", processInfo.pid);
                        }
                    } else {
                        logger.debug("进程 PID={} 运行时间={} 秒，未超过阈值", processInfo.pid, elapsedSeconds);
                    }
                    
                } catch (Exception e) {
                    logger.error("检查进程 PID={} 失败", processInfo.pid, e);
                }
            }
            
        } catch (Exception e) {
            logger.error("Windows 僵尸进程清理失败", e);
        }
        
        return cleanedCount;
    }
    
    /**
     * 查找所有 chromedriver.exe 进程
     * 
     * 使用 tasklist /FI "IMAGENAME eq chromedriver.exe" /FO CSV /NH 命令查找进程
     * 
     * CSV 格式输出示例：
     * "chromedriver.exe","1234","Console","1","12,345 K"
     * 
     * @return 进程信息列表
     * @throws Exception 如果命令执行失败
     */
    private List<WindowsProcessInfo> findWindowsChromedriverProcesses() throws Exception {
        List<WindowsProcessInfo> processes = new ArrayList<>();
        
        // 执行 tasklist /FI "IMAGENAME eq chromedriver.exe" /FO CSV /NH
        // /FI: 过滤器
        // /FO CSV: 输出格式为 CSV
        // /NH: 不显示列标题
        Process process = Runtime.getRuntime().exec(
            new String[]{"tasklist", "/FI", "IMAGENAME eq chromedriver.exe", "/FO", "CSV", "/NH"}
        );
        
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()))) {
            String line;
            while ((line = reader.readLine()) != null) {
                line = line.trim();
                
                // 跳过空行和错误信息
                if (line.isEmpty() || line.contains("INFO:") || line.contains("No tasks")) {
                    continue;
                }
                
                // 解析 CSV 行
                WindowsProcessInfo processInfo = parseWindowsProcessLine(line);
                if (processInfo != null) {
                    processes.add(processInfo);
                }
            }
        }
        
        int exitCode = process.waitFor();
        
        // tasklist 返回 0 表示成功
        if (exitCode != 0) {
            logger.warn("tasklist 命令执行异常，退出码: {}", exitCode);
        }
        
        return processes;
    }
    
    /**
     * 解析 Windows tasklist CSV 输出行
     * 
     * CSV 格式：
     * "chromedriver.exe","1234","Console","1","12,345 K"
     * 
     * 字段：
     * 0: 映像名称
     * 1: PID
     * 2: 会话名
     * 3: 会话#
     * 4: 内存使用
     * 
     * @param line CSV 行
     * @return 进程信息对象，如果解析失败返回 null
     */
    private WindowsProcessInfo parseWindowsProcessLine(String line) {
        try {
            // 移除引号并按逗号分割
            String[] parts = line.replace("\"", "").split(",");
            
            if (parts.length < 2) {
                logger.warn("无效的 tasklist 输出行: {}", line);
                return null;
            }
            
            String imageName = parts[0].trim();
            String pid = parts[1].trim();
            
            // 验证是否为 chromedriver.exe
            if (!imageName.equalsIgnoreCase("chromedriver.exe")) {
                return null;
            }
            
            return new WindowsProcessInfo(pid, imageName);
            
        } catch (Exception e) {
            logger.error("解析 tasklist 输出失败: {}", line, e);
            return null;
        }
    }
    
    /**
     * 获取 Windows 进程的运行时间（秒）
     * 
     * 使用 WMIC 命令获取进程创建时间：
     * wmic process where ProcessId=<pid> get CreationDate
     * 
     * CreationDate 格式：20240115103045.500000+480
     * 格式说明：YYYYMMDDHHmmss.ffffff+timezone
     * 
     * @param processInfo 进程信息
     * @return 运行时间（秒）
     * @throws Exception 如果命令执行失败或解析失败
     */
    private long getWindowsProcessElapsedTime(WindowsProcessInfo processInfo) throws Exception {
        // 执行 wmic process where ProcessId=<pid> get CreationDate
        Process process = Runtime.getRuntime().exec(
            new String[]{"wmic", "process", "where", "ProcessId=" + processInfo.pid, "get", "CreationDate"}
        );
        
        String creationDateStr = null;
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()))) {
            String line;
            while ((line = reader.readLine()) != null) {
                line = line.trim();
                
                // 跳过标题行和空行
                if (line.isEmpty() || line.equals("CreationDate")) {
                    continue;
                }
                
                creationDateStr = line;
                break;
            }
        }
        
        int exitCode = process.waitFor();
        if (exitCode != 0) {
            throw new Exception("wmic 命令执行失败，退出码: " + exitCode);
        }
        
        if (creationDateStr == null || creationDateStr.isEmpty()) {
            throw new Exception("无法获取进程创建时间");
        }
        
        // 解析创建时间并计算运行时间
        return parseWindowsCreationDate(creationDateStr);
    }
    
    /**
     * 解析 Windows 进程创建时间并计算运行时间
     * 
     * CreationDate 格式：20240115103045.500000+480
     * 格式说明：YYYYMMDDHHmmss.ffffff+timezone
     * 
     * 示例：
     * - "20240115103045.500000+480" -> 2024-01-15 10:30:45
     * 
     * @param creationDateStr 创建时间字符串
     * @return 运行时间（秒）
     * @throws Exception 如果格式不支持
     */
    private long parseWindowsCreationDate(String creationDateStr) throws Exception {
        try {
            // 提取日期时间部分（忽略微秒和时区）
            // 格式：YYYYMMDDHHmmss
            String dateTimePart = creationDateStr.substring(0, 14);
            
            // 解析年月日时分秒
            int year = Integer.parseInt(dateTimePart.substring(0, 4));
            int month = Integer.parseInt(dateTimePart.substring(4, 6));
            int day = Integer.parseInt(dateTimePart.substring(6, 8));
            int hour = Integer.parseInt(dateTimePart.substring(8, 10));
            int minute = Integer.parseInt(dateTimePart.substring(10, 12));
            int second = Integer.parseInt(dateTimePart.substring(12, 14));
            
            // 构造创建时间
            java.time.LocalDateTime creationTime = java.time.LocalDateTime.of(year, month, day, hour, minute, second);
            
            // 计算运行时间（当前时间 - 创建时间）
            java.time.LocalDateTime now = java.time.LocalDateTime.now();
            java.time.Duration duration = java.time.Duration.between(creationTime, now);
            
            return duration.getSeconds();
            
        } catch (Exception e) {
            throw new Exception("解析 Windows 进程创建时间失败: " + creationDateStr, e);
        }
    }
    
    /**
     * 强制杀死 Windows 进程
     * 
     * 使用 taskkill /F /PID <pid> 命令强制终止进程
     * /F: 强制终止进程
     * /PID: 指定进程 ID
     * 
     * @param pid 进程 PID
     * @return true 如果成功杀死进程
     */
    private boolean killWindowsProcess(String pid) {
        try {
            // 执行 taskkill /F /PID <pid>
            Process process = Runtime.getRuntime().exec(
                new String[]{"taskkill", "/F", "/PID", pid}
            );
            
            int exitCode = process.waitFor();
            
            if (exitCode == 0) {
                logger.info("成功杀死进程 PID={}", pid);
                return true;
            } else {
                logger.error("杀死进程失败 PID={}, 退出码: {}", pid, exitCode);
                return false;
            }
            
        } catch (Exception e) {
            logger.error("杀死进程失败 PID={}", pid, e);
            return false;
        }
    }

    @Override
    public void run(ApplicationArguments args) throws Exception {
        if (!enabled) {
            logger.info("ZombieProcessCleaner 已禁用，跳过启动");
            return;
        }

        running.set(true);
        logger.info("ZombieProcessCleaner 已启动，清理间隔: {} 毫秒，僵尸进程阈值: {} 秒",
                cleaningIntervalMs, zombieThresholdSeconds);
    }

    @Override
    public void destroy() throws Exception {
        if (!running.get()) {
            logger.info("ZombieProcessCleaner 未运行，无需停止");
            return;
        }

        running.set(false);
        logger.info("ZombieProcessCleaner 已停止");
    }

    /**
     * Windows 进程信息
     */
    private static class WindowsProcessInfo {
        final String pid;
        final String imageName;
        
        WindowsProcessInfo(String pid, String imageName) {
            this.pid = pid;
            this.imageName = imageName;
        }
    }
    
    /**
     * 判断是否为 Unix-like 系统（Linux, macOS, Unix）
     */
    private boolean isUnixLike() {
        return osName.contains("nix") 
            || osName.contains("nux") 
            || osName.contains("mac") 
            || osName.contains("darwin")
            || osName.contains("sunos");
    }
    
    /**
     * 判断是否为 Windows 系统
     */
    private boolean isWindows() {
        return osName.contains("win");
    }
    
    /**
     * 获取清理器运行状态
     * 
     * @return true 如果清理器正在运行
     */
    public boolean isRunning() {
        return running.get();
    }
    
    /**
     * 获取清理器启用状态
     * 
     * @return true 如果清理器已启用
     */
    public boolean isEnabled() {
        return enabled;
    }
}
