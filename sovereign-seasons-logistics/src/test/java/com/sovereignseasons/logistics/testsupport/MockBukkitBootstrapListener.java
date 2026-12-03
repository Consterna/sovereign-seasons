package com.sovereignseasons.logistics.testsupport;

import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.junit.platform.launcher.LauncherSession;
import org.junit.platform.launcher.LauncherSessionListener;
import org.mockbukkit.mockbukkit.MockBukkit;

/**
 * Registered via META-INF/services so the whole test session boots a MockBukkit server once,
 * before any test class runs. The hand-rolled Proxy-based fakes in this module's tests still
 * fake World/Player/CommandSender/etc. themselves; this only makes Paper's registries
 * (Material.isBlock/isItem/isAir/isSolid/isOccluding, which need RegistryAccess since 1.21.x)
 * resolve instead of throwing in a plain JVM test.
 *
 * <p>Some of Paper's registry-backed classes (Tag, MaterialTags, BlockStateMetaMock, ...) run a
 * one-time static initializer the first time any Material's block/item type is resolved. If that
 * first touch happens to land while a test is mid-assertion instead of right here, right after
 * mock() has fully returned, a transient issue in that one-time init permanently marks the class
 * "failed" for the rest of the JVM (NoClassDefFoundError on every later use). Resolving every
 * Material's block/item type once here, in a safe and known spot, avoids that ordering trap.
 */
public class MockBukkitBootstrapListener implements LauncherSessionListener {

    @Override
    public void launcherSessionOpened(LauncherSession session) {
        MockBukkit.mock();
        for (Material material : Material.values()) {
            try {
                material.isBlock();
                material.isItem();
                if (material.isItem()) {
                    new ItemStack(material);
                }
            } catch (RuntimeException ignored) {
                // Some legacy/placeholder constants have no registry entry at all; that's fine,
                // we only need the *classes* initialized, not every constant to succeed.
            }
        }
    }

    @Override
    public void launcherSessionClosed(LauncherSession session) {
        MockBukkit.unmock();
    }
}
