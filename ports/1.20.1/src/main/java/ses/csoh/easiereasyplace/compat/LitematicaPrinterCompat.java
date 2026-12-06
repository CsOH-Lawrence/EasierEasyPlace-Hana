package ses.csoh.easiereasyplace.compat;

import ses.csoh.easiereasyplace.config.EepConfig;
import fi.dy.masa.malilib.config.options.ConfigBoolean;
import fi.dy.masa.malilib.config.options.ConfigBooleanHotkeyed;
import fi.dy.masa.malilib.config.options.ConfigInteger;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.state.BlockState;

import java.lang.reflect.Method;

/**
 * Optional runtime integration for Litematica-Printer-Hana ({@code litematica-printer}).
 * Uses guarded reflection with zero hard dependency so EasierEasyPlace remains fully standalone
 * when the printer mod is absent, while cleanly cooperating across Hana-r1 and Beta28 builds when present.
 */
public final class LitematicaPrinterCompat {
    private static final String MOD_ID = "litematica-printer";

    private static volatile boolean initialized;
    private static boolean loaded;

    private static ConfigBooleanHotkeyed workSwitch;
    private static ConfigInteger workRange;
    private static ConfigBoolean checkPlayerInteractionRange;

    private static Method runtimeCurrentOrNull;
    private static Method runtimeHasPendingMaterialRequest;
    private static Method runtimeContainerSync;
    private static Method containerGuardManualUse;
    private static Method containerGuardManualInput;

    private static Method quickShulkerPending;
    private static Method quickShulkerShouldPause;
    private static Method takeItOutAwaiting;
    private static Method manualEasyPlaceWaiting;

    private static Method sendLookIgnoringQueuedLook;
    private static Method playerHasAccessToItem;
    private static Method switchToItems;
    private static Method switchToBestToolPos;
    private static Method switchToBestToolState;

    private LitematicaPrinterCompat() {
    }

    private static void ensureInitialized() {
        if (initialized) {
            return;
        }
        synchronized (LitematicaPrinterCompat.class) {
            if (initialized) {
                return;
            }
            loaded = FabricLoader.getInstance().isModLoaded(MOD_ID);
            if (loaded) {
                bindReflectiveHandles();
            }
            initialized = true;
        }
    }

    private static void bindReflectiveHandles() {
        try {
            Class<?> coreClass = Class.forName("me.aleksilassila.litematica.printer.config.Configs$Core");
            workSwitch = getStaticField(coreClass, "WORK_SWITCH", ConfigBooleanHotkeyed.class);
            workRange = getStaticField(coreClass, "WORK_RANGE", ConfigInteger.class);
            checkPlayerInteractionRange = getStaticField(coreClass, "CHECK_PLAYER_INTERACTION_RANGE", ConfigBoolean.class);
        } catch (Throwable ignored) {
        }

        try {
            Class<?> runtimeAccess = Class.forName("me.aleksilassila.litematica.printer.runtime.RuntimeAccess");
            runtimeCurrentOrNull = findMethod(runtimeAccess, "currentOrNull");
            Class<?> printerRuntime = Class.forName("me.aleksilassila.litematica.printer.runtime.PrinterRuntime");
            runtimeHasPendingMaterialRequest = findMethod(printerRuntime, "hasPendingMaterialRequest");
            runtimeContainerSync = findMethod(printerRuntime, "containerSync");
            Class<?> containerSync = Class.forName("me.aleksilassila.litematica.printer.integration.containersync.ContainerSyncController");
            containerGuardManualUse = findMethod(containerSync, "guardManualUse");
            containerGuardManualInput = findMethod(containerSync, "guardManualInput");
        } catch (Throwable ignored) {
        }

        try {
            Class<?> qs = Class.forName("me.aleksilassila.litematica.printer.utils.mods.QuickShulkerBridge");
            quickShulkerPending = findMethod(qs, "inventoryOperationPending");
            quickShulkerShouldPause = findMethod(qs, "shouldPause");
        } catch (Throwable ignored) {
        }

        try {
            Class<?> tio = Class.forName("me.aleksilassila.litematica.printer.utils.mods.TakeItOutUtils");
            takeItOutAwaiting = findMethod(tio, "isAwaitingStack");
        } catch (Throwable ignored) {
        }

        try {
            Class<?> mep = Class.forName("me.aleksilassila.litematica.printer.integration.inventory.ManualEasyPlace");
            manualEasyPlaceWaiting = findMethod(mep, "waiting");
        } catch (Throwable ignored) {
        }

        try {
            Class<?> netUtils = Class.forName("me.aleksilassila.litematica.printer.utils.minecraft.NetworkUtils");
            sendLookIgnoringQueuedLook = findMethod(netUtils, "sendLookPacketIgnoringQueuedLook",
                    LocalPlayer.class, float.class, float.class);
        } catch (Throwable ignored) {
        }

        try {
            Class<?> invUtils = Class.forName("me.aleksilassila.litematica.printer.utils.InventoryUtils");
            playerHasAccessToItem = findMethod(invUtils, "playerHasAccessToItem", LocalPlayer.class, Item.class);
            switchToItems = findMethod(invUtils, "switchToItems", LocalPlayer.class, Item[].class);
            switchToBestToolPos = findMethod(invUtils, "switchToBestTool",
                    LocalPlayer.class, BlockState.class, BlockPos.class);
            switchToBestToolState = findMethod(invUtils, "switchToBestTool", LocalPlayer.class, BlockState.class);
        } catch (Throwable ignored) {
        }
    }

    public static boolean isLoaded() {
        ensureInitialized();
        return loaded;
    }

    /** True when Hana Printer's master switch is currently active. */
    public static boolean isPrinterWorkSwitchEnabled() {
        ensureInitialized();
        return loaded && workSwitch != null && workSwitch.getBooleanValue();
    }

    /** True when Hana Printer has an ongoing container sync, QuickShulker/TakeItOut/VoidWarehouse restock, or manual EasyPlace wait. */
    public static boolean isInventoryBridgeBusy() {
        ensureInitialized();
        if (!loaded) {
            return false;
        }
        if (invokeBool(quickShulkerPending, null) || invokeBool(quickShulkerShouldPause, null)
                || invokeBool(takeItOutAwaiting, null) || invokeBool(manualEasyPlaceWaiting, null)) {
            return true;
        }
        Object runtime = invokeObj(runtimeCurrentOrNull, null);
        if (runtime != null) {
            if (invokeBool(runtimeHasPendingMaterialRequest, runtime)) {
                return true;
            }
            Object sync = invokeObj(runtimeContainerSync, runtime);
            if (sync != null && (invokeBool(containerGuardManualUse, sync) || invokeBool(containerGuardManualInput, sync))) {
                return true;
            }
        }
        return false;
    }

    /** True when EasierEasyPlace should pause and yield to Hana Printer to avoid packet/inventory conflicts. */
    public static boolean shouldYield(EepConfig config) {
        if (!config.printerHanaCompat || !isLoaded()) {
            return false;
        }
        return isPrinterWorkSwitchEnabled() || isInventoryBridgeBusy();
    }

    /**
     * Sends a rotation packet using Hana Printer's bypass helper so its {@code MixinServerboundMovePlayerPacket}
     * cannot overwrite our block-facing rotation with a stale queued printer look.
     */
    public static boolean trySendLookIgnoringPrinterOverride(EepConfig config, LocalPlayer player, float yaw, float pitch) {
        if (!config.printerHanaCompat || !isLoaded() || sendLookIgnoringQueuedLook == null || player == null) {
            return false;
        }
        try {
            sendLookIgnoringQueuedLook.invoke(null, player, yaw, pitch);
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    /** Read-only check whether Hana Printer can supply {@code item} (backpack, QuickShulker, TakeItOut, or VoidWarehouse). */
    public static boolean canRestockItem(EepConfig config, LocalPlayer player, Item item) {
        if (!config.printerHanaCompat || !config.printerHanaRestock || !isLoaded()
                || playerHasAccessToItem == null || switchToItems == null || player == null || item == null) {
            return false;
        }
        return invokeBool(playerHasAccessToItem, null, player, item);
    }

    /**
     * Pulls {@code item} into the player's main hand via Hana Printer's inventory/shulker/warehouse bridge.
     * Returns {@code true} only when the item is immediately ready in hand.
     */
    public static boolean switchToItem(EepConfig config, LocalPlayer player, Item item) {
        if (!config.printerHanaCompat || !config.printerHanaRestock || !isLoaded()
                || switchToItems == null || player == null || item == null) {
            return false;
        }
        return invokeBool(switchToItems, null, player, new Item[]{item});
    }

    /**
     * Selects the best tool from the full inventory using Hana Printer's selector (which also respects
     * its tool durability reserve setting). Returns {@code true} if Hana handled tool selection.
     */
    public static boolean trySwitchToBestTool(EepConfig config, LocalPlayer player, BlockState state, BlockPos pos) {
        if (!config.printerHanaCompat || !config.printerHanaRestock || !isLoaded()
                || player == null || state == null) {
            return false;
        }
        if (switchToBestToolPos != null && pos != null) {
            return invokeBool(switchToBestToolPos, null, player, state, pos);
        }
        if (switchToBestToolState != null) {
            return invokeBool(switchToBestToolState, null, player, state);
        }
        return false;
    }

    /** Returns the active work range, optionally synced from Hana Printer's {@code WORK_RANGE}. */
    public static double getEffectiveWorkRange(EepConfig config) {
        if (config.printerHanaCompat && config.syncPrinterRange && isLoaded() && workRange != null) {
            return Math.max(1, Math.min(256, workRange.getIntegerValue()));
        }
        return config.interactionRange;
    }

    /** Returns whether server interaction range should be enforced, optionally synced from Hana Printer. */
    public static boolean shouldRespectServerInteractionRange(EepConfig config) {
        if (config.printerHanaCompat && config.syncPrinterRange && isLoaded() && checkPlayerInteractionRange != null) {
            return checkPlayerInteractionRange.getBooleanValue();
        }
        return config.respectServerInteractionRange;
    }

    private static <T> T getStaticField(Class<?> owner, String name, Class<T> type) {
        try {
            Object value = owner.getField(name).get(null);
            return type.isInstance(value) ? type.cast(value) : null;
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static Method findMethod(Class<?> owner, String name, Class<?>... params) {
        try {
            return owner.getMethod(name, params);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static boolean invokeBool(Method method, Object target, Object... args) {
        if (method == null) {
            return false;
        }
        try {
            Object result = method.invoke(target, args);
            return result instanceof Boolean b && b;
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static Object invokeObj(Method method, Object target, Object... args) {
        if (method == null) {
            return null;
        }
        try {
            return method.invoke(target, args);
        } catch (Throwable ignored) {
            return null;
        }
    }
}
