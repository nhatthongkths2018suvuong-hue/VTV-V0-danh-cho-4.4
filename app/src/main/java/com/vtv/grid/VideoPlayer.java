package com.vtv.grid;

import android.content.Context;
import android.view.TextureView;
import android.view.View;

import com.google.android.exoplayer2.ExoPlayer;
import com.google.android.exoplayer2.MediaItem;
import com.google.android.exoplayer2.PlaybackException;
import com.google.android.exoplayer2.Player;
import com.google.android.exoplayer2.source.MediaSource;
import com.google.android.exoplayer2.source.ProgressiveMediaSource;
import com.google.android.exoplayer2.source.hls.HlsMediaSource;
import com.google.android.exoplayer2.trackselection.DefaultTrackSelector;
import com.google.android.exoplayer2.upstream.DefaultHttpDataSource;

/**
 * Bộ phát video bằng ExoPlayer (tự giải mã HLS, không phụ thuộc WebView / trình phát hệ thống của máy cũ).
 * Hình ảnh vẽ lên một TextureView nằm SAU WebView; WebView để trong suốt nên OSD/thông báo vẫn hiện đè lên video.
 * Mọi hàm phải gọi từ luồng giao diện (UI thread).
 */
final class VideoPlayer {

    interface Listener {
        /** type: "playing" | "waiting" | "error" | "fatal" (không khởi tạo được ExoPlayer). */
        void onVideoEvent(String type, String detail);
    }

    private final Context ctx;
    private final TextureView view;
    private final String userAgent;
    private final Listener listener;

    private ExoPlayer player;
    private DefaultTrackSelector selector;
    private boolean active = false;

    VideoPlayer(Context ctx, TextureView view, String userAgent, Listener listener) {
        this.ctx = ctx;
        this.view = view;
        this.userAgent = userAgent;
        this.listener = listener;
    }

    private void ensurePlayer() {
        if (player != null) return;
        selector = new DefaultTrackSelector(ctx);
        player = new ExoPlayer.Builder(ctx).setTrackSelector(selector).build();
        player.setVideoTextureView(view);
        player.addListener(new Player.Listener() {
            @Override
            public void onPlaybackStateChanged(int state) {
                if (!active) return;
                if (state == Player.STATE_READY) {
                    listener.onVideoEvent("playing", "");
                } else if (state == Player.STATE_BUFFERING) {
                    listener.onVideoEvent("waiting", "");
                }
            }

            @Override
            public void onPlayerError(PlaybackException error) {
                if (!active) return;
                listener.onVideoEvent("error", describe(error));
            }
        });
    }

    private static String describe(PlaybackException e) {
        String s = e.getErrorCodeName();
        Throwable c = e.getCause();
        if (c != null) {
            s += ": " + c.getClass().getSimpleName();
            String m = c.getMessage();
            if (m != null && m.length() > 0) s += " " + m;
        }
        return s.length() > 110 ? s.substring(0, 110) : s;
    }

    private static boolean isProgressive(String url) {
        String u = url.toLowerCase(java.util.Locale.ROOT);
        int q = u.indexOf('?');
        if (q >= 0) u = u.substring(0, q);
        return u.endsWith(".mp4") || u.endsWith(".mkv") || u.endsWith(".webm") || u.endsWith(".mp3")
                || u.endsWith(".aac") || u.endsWith(".flv") || u.endsWith(".avi");
    }

    /** Phát url. maxHeight > 0: không chọn luồng cao hơn chiều cao này (HLS nhiều chất lượng). */
    void play(String url, int maxHeight) {
        try {
            ensurePlayer();
            active = true;
            selector.setParameters(selector.buildUponParameters()
                    .setMaxVideoSize(Integer.MAX_VALUE, maxHeight > 0 ? maxHeight : Integer.MAX_VALUE)
                    .build());
            DefaultHttpDataSource.Factory http = new DefaultHttpDataSource.Factory()
                    .setUserAgent(userAgent)
                    .setAllowCrossProtocolRedirects(true)
                    .setConnectTimeoutMs(10000)
                    .setReadTimeoutMs(10000);
            MediaItem item = MediaItem.fromUri(url);
            MediaSource src = isProgressive(url)
                    ? new ProgressiveMediaSource.Factory(http).createMediaSource(item)
                    : new HlsMediaSource.Factory(http).createMediaSource(item);
            view.setVisibility(View.VISIBLE);
            player.setMediaSource(src);
            player.prepare();
            player.setPlayWhenReady(true);
        } catch (Throwable t) {
            active = false;
            listener.onVideoEvent("fatal", t.getClass().getSimpleName() + ": " + t.getMessage());
        }
    }

    void stop() {
        active = false;
        try {
            if (player != null) {
                player.stop();
                player.clearMediaItems();
            }
        } catch (Throwable ignored) {
        }
        view.setVisibility(View.GONE);
    }

    void pause() {
        try {
            if (player != null && active) player.setPlayWhenReady(false);
        } catch (Throwable ignored) {
        }
    }

    void resume() {
        try {
            if (player != null && active) player.setPlayWhenReady(true);
        } catch (Throwable ignored) {
        }
    }

    void release() {
        active = false;
        try {
            if (player != null) player.release();
        } catch (Throwable ignored) {
        }
        player = null;
    }
}
