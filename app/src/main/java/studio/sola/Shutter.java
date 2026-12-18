package studio.sola;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.SoundPool;
import android.os.Build;
import android.os.VibrationAttributes;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.provider.Settings;
import android.view.HapticFeedbackConstants;
import android.view.View;

final class Shutter {
    private final AudioManager audio;
    private final Vibrator motor;
    private final AudioAttributes touch = new AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build();
    private final SoundPool pool = new SoundPool.Builder()
        .setMaxStreams(1).setAudioAttributes(touch).build();
    private final int sound;
    private boolean ready;

    Shutter(Context context) {
        audio = context.getSystemService(AudioManager.class);
        motor = context.getSystemService(Vibrator.class);
        pool.setOnLoadCompleteListener((p, id, status) -> ready = status == 0);
        sound = pool.load(context, R.raw.shutter, 1);
    }

    void play(View view) {
        if (ready && audio.getRingerMode() == AudioManager.RINGER_MODE_NORMAL
                && !audio.isStreamMute(AudioManager.STREAM_SYSTEM)) {
            pool.play(sound, .54f, .54f, 1, 0, 1f);
        }
        if (!view.isHapticFeedbackEnabled() || motor == null || !motor.hasVibrator()
                || Settings.System.getInt(view.getContext().getContentResolver(),
                    Settings.System.HAPTIC_FEEDBACK_ENABLED, 1) == 0) return;
        if (!motor.hasAmplitudeControl()) {
            view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
            return;
        }
        // Two impulses line up with the mechanical transients 60 ms apart.
        VibrationEffect pulse = VibrationEffect.createWaveform(
            new long[]{12, 48, 9}, new int[]{95, 0, 48}, -1);
        if (Build.VERSION.SDK_INT >= 33) {
            motor.vibrate(pulse, new VibrationAttributes.Builder()
                .setUsage(VibrationAttributes.USAGE_TOUCH).build());
        } else {
            motor.vibrate(pulse, touch);
        }
    }

    void release() {
        ready = false;
        pool.release();
    }
}
