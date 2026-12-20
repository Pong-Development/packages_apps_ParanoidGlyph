/*
 * Copyright (C) 2022-2024 Paranoid Android
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package co.aospa.glyph.Services;

import android.content.Intent;
import android.media.AudioManager;
import android.net.Uri;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.IBinder;
import android.os.Looper;
import android.telecom.Call;
import android.telecom.InCallService;
import android.telecom.PhoneAccountHandle;
import android.telephony.TelephonyManager;
import android.util.Log;

import java.util.HashSet;
import java.util.Objects;
import java.util.Set;

import co.aospa.glyph.Constants.Constants;
import co.aospa.glyph.Manager.AnimationManager;
import co.aospa.glyph.Manager.SettingsManager;
import co.aospa.glyph.Utils.ResourceUtils;

public class CallReceiverService extends InCallService {

    private static final String TAG = "GlyphCallReceiverService";
    private static final boolean DEBUG = true;

    private AudioManager mAudioManager;
    private TelephonyManager mTelephonyManager;

    private HandlerThread thread;
    private Handler mThreadHandler;

    private final Set<Call> mRingingCalls = new HashSet<>();
    private String mActiveAnimation = null;
    private boolean mActiveReversed = false;
    private boolean mSilenced = false;

    @Override
    public void onCallAdded(Call call) {
        super.onCallAdded(call);

        if (call.getDetails().getState() == Call.STATE_RINGING) {
            mRingingCalls.add(call);
            handleRingingCall(call);
        }

        call.registerCallback(new Call.Callback() {
            @Override
            public void onStateChanged(Call call, int state) {
                switch (state) {
                    case Call.STATE_RINGING:
                        mRingingCalls.add(call);
                        handleRingingCall(call);
                        break;
                    case Call.STATE_ACTIVE, Call.STATE_DISCONNECTED:
                        mRingingCalls.remove(call);
                        if (mRingingCalls.isEmpty()) {
                            mSilenced = false;
                            disableCallAnimation();
                        }
                        break;
                }
            }
        });
    }

    @Override
    public void onCreate() {
        super.onCreate();
        if (DEBUG) Log.d(TAG, "Creating service");

        if (Constants.CONTEXT == null) {
            Constants.CONTEXT = getApplicationContext();
        }

        thread = new HandlerThread("CallReceiverService");
        thread.start();
        Looper looper = thread.getLooper();
        mThreadHandler = new Handler(looper);

        mAudioManager = getSystemService(AudioManager.class);
        mTelephonyManager = getSystemService(TelephonyManager.class);
        mAudioManager.addOnModeChangedListener(
                getMainExecutor(), mAudioManagerOnModeChangedListener);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (Constants.CONTEXT == null) {
            Constants.CONTEXT = getApplicationContext();
        }
        return START_STICKY;
    }

    @Override
    public IBinder onBind(Intent intent) {
        if (Constants.CONTEXT == null) {
            Constants.CONTEXT = getApplicationContext();
        }
        if (!SettingsManager.isGlyphCallEnabled()) {
            return null;
        }

        return super.onBind(intent);
    }

    @Override
    public void onCallRemoved(Call call) {
        super.onCallRemoved(call);
        mRingingCalls.remove(call);
        if (mRingingCalls.isEmpty()) {
            mSilenced = false;
            disableCallAnimation();
        }
    }

    @Override
    public void onSilenceRinger() {
        if (DEBUG) Log.d(TAG, "onSilenceRinger");
        mSilenced = true;
        if (SettingsManager.isGlyphCallStopOnSilenceEnabled()) {
            disableCallAnimation();
        }
    }

    @Override
    public void onDestroy() {
        if (DEBUG) Log.d(TAG, "Destroying service");
        mAudioManager.removeOnModeChangedListener(mAudioManagerOnModeChangedListener);
        mRingingCalls.clear();
        mSilenced = false;
        disableCallAnimation();
        thread.quit();
        super.onDestroy();
    }

    private String getCallingPkg(Call call) {
        PhoneAccountHandle handle = call.getDetails().getAccountHandle();
        if (handle != null) {
            String pkg = handle.getComponentName().getPackageName();
            if (DEBUG) Log.d(TAG, "Call from package: " + pkg);
            return pkg;
        }
        return null;
    }

    private int resolveContactId(Call.Details details) {
        Uri handle = details.getHandle();
        if (handle == null || !"tel".equals(handle.getScheme())) {
            return 0;
        }

        String number = handle.getSchemeSpecificPart();
        if (number == null || number.isEmpty()) {
            return 0;
        }

        String id = ResourceUtils.getContactIdForNumber(number);
        return id != null ? Integer.parseInt(id) : 0;
    }

    private void handleRingingCall(Call call) {
        if (!SettingsManager.isGlyphCallEnabled()) {
            disableCallAnimation();
            return;
        }
        if (mSilenced && SettingsManager.isGlyphCallStopOnSilenceEnabled()) {
            return;
        }

        int contactId = resolveContactId(call.getDetails());
        String callingPkg = getCallingPkg(call);

        String anim;
        boolean reversed;
        if (contactId != 0 && SettingsManager.contactHasGlyphCallConfig(contactId)) {
            anim = SettingsManager.getGlyphCallAnimation(contactId);
            reversed = SettingsManager.isGlyphCallAnimationReversed(contactId);
        } else if (callingPkg != null && !SettingsManager.isGlyphCallEnabled(callingPkg)) {
            disableCallAnimation();
            return;
        } else if (callingPkg != null && SettingsManager.appHasGlyphCallConfig(callingPkg)) {
            anim = SettingsManager.getGlyphCallAnimation(callingPkg);
            reversed = SettingsManager.isGlyphCallAnimationReversed(callingPkg);
        } else {
            anim = SettingsManager.getGlyphCallAnimation();
            reversed = SettingsManager.isGlyphCallAnimationReversed();
        }

        startCallAnimation(anim, reversed);
    }

    private void startCallAnimation(String anim, boolean reversed) {
        if (mActiveAnimation != null
                && Objects.equals(mActiveAnimation, anim)
                && mActiveReversed == reversed) {
            return;
        }
        if (mActiveAnimation != null) {
            disableCallAnimation();
        }
        if (DEBUG) Log.d(TAG, "enableCallAnimation: " + anim);
        mActiveAnimation = anim;
        mActiveReversed = reversed;
        mThreadHandler.post(() -> AnimationManager.playCall(anim, reversed));
    }

    private void disableCallAnimation() {
        if (DEBUG) Log.d(TAG, "disableCallAnimation");
        mThreadHandler.removeCallbacksAndMessages(null);
        mActiveAnimation = null;
        mActiveReversed = false;
        AnimationManager.stopCall();
    }

    private boolean isTelephonyRinging() {
        if (mTelephonyManager == null) {
            return false;
        }
        try {
            return mTelephonyManager.getCallState() == TelephonyManager.CALL_STATE_RINGING;
        } catch (SecurityException e) {
            return false;
        }
    }

    private final AudioManager.OnModeChangedListener mAudioManagerOnModeChangedListener
            = mode -> {
                if (DEBUG) Log.d(TAG, "mAudioManagerOnModeChangedListener: " + mode);
                if (mode == AudioManager.MODE_RINGTONE) {
                    mSilenced = false;
                    if (SettingsManager.isGlyphCallEnabled() && mActiveAnimation == null) {
                        startCallAnimation(
                                SettingsManager.getGlyphCallAnimation(),
                                SettingsManager.isGlyphCallAnimationReversed());
                    }
                } else if (mode == AudioManager.MODE_IN_CALL
                        || mode == AudioManager.MODE_IN_COMMUNICATION) {
                    mSilenced = false;
                    disableCallAnimation();
                } else if (SettingsManager.isGlyphCallStopOnSilenceEnabled()
                        || (mRingingCalls.isEmpty() && !isTelephonyRinging())) {
                    disableCallAnimation();
                }
            };
}
