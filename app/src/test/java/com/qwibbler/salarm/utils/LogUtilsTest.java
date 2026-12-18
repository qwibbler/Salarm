package com.qwibbler.salarm.utils;

import static org.junit.Assert.assertTrue;

import org.junit.Before;
import org.junit.Test;

public class LogUtilsTest {

    private LogUtils.Logger mLogger;

    @Before
    public void setUp() {
        mLogger = new LogUtils.Logger("TestTag");
    }

    @Test
    public void testErrorAndWtfAlwaysLoggable() {
        assertTrue("Error logging should always be loggable", mLogger.isErrorLoggable());
        assertTrue("WTF logging should always be loggable", mLogger.isWtfLoggable());
        assertTrue("Warn logging should always be loggable", mLogger.isWarnLoggable());
    }
}
