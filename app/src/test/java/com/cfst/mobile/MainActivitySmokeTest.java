package com.cfst.mobile;

import static org.junit.Assert.assertNotNull;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** Launch smoke test: guards against startup crashes (theme/layout/binding). */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class MainActivitySmokeTest {
    @Test
    public void mainActivityLaunches() {
        MainActivity activity = Robolectric.buildActivity(MainActivity.class).setup().get();
        assertNotNull(activity.findViewById(R.id.startBtn));
        assertNotNull(activity.findViewById(R.id.resultList));
        assertNotNull(activity.findViewById(R.id.refreshIpBtn));
    }
}
