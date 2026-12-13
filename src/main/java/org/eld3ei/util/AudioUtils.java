package org.eld3ei.util;

import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import javax.sound.sampled.LineEvent;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * 提示音播放。
 * 音频从 classpath 读取，打包成 exe 后依然可用；播放放在后台线程，不阻塞键盘钩子。
 */
public final class AudioUtils {

    private static final Logger LOG = Logger.getLogger(AudioUtils.class.getName());
    private static final Map<String, byte[]> CACHE = new ConcurrentHashMap<>();
    private static final ExecutorService PLAYER = Executors.newSingleThreadExecutor(task -> {
        Thread thread = new Thread(task, "audio-player");
        thread.setDaemon(true);
        return thread;
    });

    private AudioUtils() {
    }

    public static void playSound(String soundFileName) {
        PLAYER.submit(() -> play(soundFileName));
    }

    private static void play(String soundFileName) {
        try {
            byte[] data = CACHE.computeIfAbsent(soundFileName, AudioUtils::readResource);
            if (data == null) {
                return;
            }
            try (AudioInputStream stream = AudioSystem.getAudioInputStream(new ByteArrayInputStream(data))) {
                Clip clip = AudioSystem.getClip();
                clip.addLineListener(event -> {
                    if (event.getType() == LineEvent.Type.STOP) {
                        clip.close();
                    }
                });
                clip.open(stream);
                clip.start();
            }
        } catch (Exception e) {
            LOG.log(Level.FINE, "播放提示音失败: " + soundFileName, e);
        }
    }

    private static byte[] readResource(String soundFileName) {
        try (InputStream in = AudioUtils.class.getResourceAsStream("/audio/" + soundFileName)) {
            if (in == null) {
                LOG.warning("找不到提示音资源: " + soundFileName);
                return null;
            }
            return in.readAllBytes();
        } catch (IOException e) {
            LOG.log(Level.WARNING, "读取提示音失败: " + soundFileName, e);
            return null;
        }
    }
}