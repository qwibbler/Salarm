// SPDX-License-Identifier: GPL-3.0-only

package com.qwibbler.salarm.settings.custompreference;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.SharedPreferences;

import org.junit.Before;
import org.junit.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;

public class AutoOverrideManagerTest {

    private FakeSharedPreferences mPrefs;

    @Before
    public void setUp() {
        mPrefs = new FakeSharedPreferences();
    }

    @Test
    public void testBooleanManager_autoAndOverrides() {
        String normalKey = "normal_bool";
        String overrideKey = "override_bool";

        AutoOverrideManager.BooleanManager manager = new AutoOverrideManager.BooleanManager(mPrefs, normalKey, overrideKey, false);

        // Auto state (null override) + normal FALSE -> effective FALSE
        assertFalse(manager.isOverridden());
        assertFalse(manager.getEffectiveValue());

        // Normal becomes TRUE -> effective TRUE
        mPrefs.edit().putBoolean(normalKey, true).apply();
        assertTrue(manager.getEffectiveValue());

        // Explicit FALSE override -> effective FALSE even though normal is TRUE
        manager.setOverride(false);
        assertTrue(manager.isOverridden());
        assertFalse(manager.getEffectiveValue());

        // Explicit TRUE override -> effective TRUE
        manager.setOverride(true);
        assertTrue(manager.isOverridden());
        assertTrue(manager.getEffectiveValue());

        // Reset to auto -> stored override cleared, effective returns to normal (TRUE)
        manager.resetToAuto();
        assertFalse(manager.isOverridden());
        assertTrue(manager.getEffectiveValue());
    }

    @Test
    public void testIntegerManager_autoAndOverrides() {
        String normalKey = "normal_int";
        String overrideKey = "override_int";

        AutoOverrideManager.IntegerManager manager = new AutoOverrideManager.IntegerManager(mPrefs, normalKey, overrideKey, 10);

        // Auto state + normal 20 -> effective 20
        mPrefs.edit().putInt(normalKey, 20).apply();
        assertFalse(manager.isOverridden());
        assertEquals(Integer.valueOf(20), manager.getEffectiveValue());

        // Explicit zero override -> effective 0 (distinguishable from Auto)
        manager.setOverride(0);
        assertTrue(manager.isOverridden());
        assertEquals(Integer.valueOf(0), manager.getEffectiveValue());

        // Explicit 50 override -> effective 50
        manager.setOverride(50);
        assertTrue(manager.isOverridden());
        assertEquals(Integer.valueOf(50), manager.getEffectiveValue());

        // Reset to auto -> returns to normal (20)
        manager.resetToAuto();
        assertFalse(manager.isOverridden());
        assertEquals(Integer.valueOf(20), manager.getEffectiveValue());
    }

    @Test
    public void testStringManager_autoAndOverrides() {
        String normalKey = "normal_string";
        String overrideKey = "override_string";

        AutoOverrideManager.StringManager manager = new AutoOverrideManager.StringManager(mPrefs, normalKey, overrideKey, "default");

        // Auto state + normal "optionA" -> effective "optionA"
        mPrefs.edit().putString(normalKey, "optionA").apply();
        assertFalse(manager.isOverridden());
        assertEquals("optionA", manager.getEffectiveValue());

        // Explicit "optionB" override -> effective "optionB"
        manager.setOverride("optionB");
        assertTrue(manager.isOverridden());
        assertEquals("optionB", manager.getEffectiveValue());

        // Changing normal selection does not affect explicit override
        mPrefs.edit().putString(normalKey, "optionC").apply();
        assertEquals("optionB", manager.getEffectiveValue());

        // Reset to auto -> returns to current normal ("optionC")
        manager.resetToAuto();
        assertFalse(manager.isOverridden());
        assertEquals("optionC", manager.getEffectiveValue());
    }

    @Test
    public void testReactiveBehavior() {
        String normalKey = "normal_reactive";
        String overrideKey = "override_reactive";

        AutoOverrideManager.BooleanManager manager = new AutoOverrideManager.BooleanManager(mPrefs, normalKey, overrideKey, false);

        AtomicBoolean notifiedValue = new AtomicBoolean(false);
        AtomicBoolean notifiedOverridden = new AtomicBoolean(true);

        manager.setListener((val, overridden) -> {
            notifiedValue.set(val);
            notifiedOverridden.set(overridden);
        });

        // Changing normal key triggers listener
        mPrefs.edit().putBoolean(normalKey, true).apply();
        assertTrue(notifiedValue.get());
        assertFalse(notifiedOverridden.get());

        // Setting override triggers listener
        manager.setOverride(false);
        assertFalse(notifiedValue.get());
        assertTrue(notifiedOverridden.get());

        manager.release();
    }

    private static class FakeSharedPreferences implements SharedPreferences {
        private final Map<String, Object> mMap = new HashMap<>();
        private final List<OnSharedPreferenceChangeListener> mListeners = new ArrayList<>();

        @Override
        public Map<String, ?> getAll() {
            return new HashMap<>(mMap);
        }

        @Override
        public String getString(String key, String defValue) {
            Object v = mMap.get(key);
            return v instanceof String ? (String) v : defValue;
        }

        @Override
        public Set<String> getStringSet(String key, Set<String> defValues) {
            Object v = mMap.get(key);
            return v instanceof Set ? (Set<String>) v : defValues;
        }

        @Override
        public int getInt(String key, int defValue) {
            Object v = mMap.get(key);
            return v instanceof Integer ? (Integer) v : defValue;
        }

        @Override
        public long getLong(String key, long defValue) {
            Object v = mMap.get(key);
            return v instanceof Long ? (Long) v : defValue;
        }

        @Override
        public float getFloat(String key, float defValue) {
            Object v = mMap.get(key);
            return v instanceof Float ? (Float) v : defValue;
        }

        @Override
        public boolean getBoolean(String key, boolean defValue) {
            Object v = mMap.get(key);
            return v instanceof Boolean ? (Boolean) v : defValue;
        }

        @Override
        public boolean contains(String key) {
            return mMap.containsKey(key);
        }

        @Override
        public Editor edit() {
            return new FakeEditor();
        }

        @Override
        public void registerOnSharedPreferenceChangeListener(OnSharedPreferenceChangeListener listener) {
            mListeners.add(listener);
        }

        @Override
        public void unregisterOnSharedPreferenceChangeListener(OnSharedPreferenceChangeListener listener) {
            mListeners.remove(listener);
        }

        private class FakeEditor implements Editor {
            private final Map<String, Object> mTempMap = new HashMap<>(mMap);

            @Override
            public Editor putString(String key, String value) {
                mTempMap.put(key, value);
                return this;
            }

            @Override
            public Editor putStringSet(String key, Set<String> values) {
                mTempMap.put(key, values);
                return this;
            }

            @Override
            public Editor putInt(String key, int value) {
                mTempMap.put(key, value);
                return this;
            }

            @Override
            public Editor putLong(String key, long value) {
                mTempMap.put(key, value);
                return this;
            }

            @Override
            public Editor putFloat(String key, float value) {
                mTempMap.put(key, value);
                return this;
            }

            @Override
            public Editor putBoolean(String key, boolean value) {
                mTempMap.put(key, value);
                return this;
            }

            @Override
            public Editor remove(String key) {
                mTempMap.remove(key);
                return this;
            }

            @Override
            public Editor clear() {
                mTempMap.clear();
                return this;
            }

            @Override
            public boolean commit() {
                apply();
                return true;
            }

            @Override
            public void apply() {
                mMap.clear();
                mMap.putAll(mTempMap);
                for (OnSharedPreferenceChangeListener listener : new ArrayList<>(mListeners)) {
                    for (String key : mMap.keySet()) {
                        listener.onSharedPreferenceChanged(FakeSharedPreferences.this, key);
                    }
                }
            }
        }
    }
}
