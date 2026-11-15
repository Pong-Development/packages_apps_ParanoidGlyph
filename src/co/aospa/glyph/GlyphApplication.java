package co.aospa.glyph;

import android.app.Application;

import co.aospa.glyph.Constants.Constants;

public class GlyphApplication extends Application {

    @Override
    public void onCreate() {
        super.onCreate();
        Constants.CONTEXT = getApplicationContext();
    }
}
