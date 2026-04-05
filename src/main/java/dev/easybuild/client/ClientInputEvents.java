package dev.easybuild.client;

import dev.easybuild.ShapeMode;

import net.minecraft.client.Minecraft;
import net.minecraft.world.item.BlockItem;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.InputEvent;

/**
 * Cancels the use-key <em>before</em> {@link net.minecraft.client.Minecraft#startUseItem} runs. Cancelling only
 * {@link net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock} is not enough: vanilla still
 * sends {@code ServerboundUseItemOnPacket} from {@code useItemOn}’s prediction path.
 */
public final class ClientInputEvents {
    private ClientInputEvents() {
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onUseKeyBeforeVanilla(InputEvent.InteractionKeyMappingTriggered event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.screen != null) {
            return;
        }
        if (event.getKeyMapping() != mc.options.keyUse) {
            return;
        }
        ShapeMode mode = ShapeBuildState.mode();
        if (!mode.usesMultiPointShape()) {
            return;
        }
        if (!(mc.player.getItemInHand(event.getHand()).getItem() instanceof BlockItem)) {
            return;
        }
        event.setCanceled(true);
        event.setSwingHand(false);
        EasyBuildClientStructureBuilder.onMultipointUseInput(mc, event.getHand());
    }
}
