package com.abdur.necromancy.realm;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

/** Opens a realm portal in a finished frame and, inside a realm, points the way. It is a key, so it is not used up. */
public class DragonsSealKeyItem extends Item {
    public DragonsSealKeyItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        Player player = context.getPlayer();
        BlockPos inside = context.getClickedPos().relative(context.getClickedFace());
        for (Act act : Act.all()) {
            for (Direction.Axis axis : new Direction.Axis[] {Direction.Axis.X, Direction.Axis.Z}) {
                BlockPos corner = RealmPortalBlock.findFrame(level, act, inside, axis);
                if (corner == null)
                    continue;
                if (act.needs() != null && player != null && !player.isCreative()
                        && !player.getInventory().hasAnyMatching(held -> held.is(act.needs().get()))) {
                    player.displayClientMessage(Component.translatable("item.necromancy.dragons_seal_key.needs",
                            act.needs().get().getDescription()), true);
                    return InteractionResult.FAIL;
                }
                if (!level.isClientSide) {
                    RealmPortalBlock.fill(level, act.portal().get(), corner, axis);
                    // Start on the realm now, while the player is still walking to the portal
                    net.minecraft.server.level.ServerLevel realm = level.getServer().getLevel(act.dimension());
                    if (realm != null)
                        RealmSites.ready(realm, act);
                    level.playSound(null, inside, SoundEvents.PORTAL_TRIGGER, SoundSource.BLOCKS, .6f, 1.6f);
                }
                return InteractionResult.sidedSuccess(level.isClientSide);
            }
        }
        return InteractionResult.PASS;
    }

    /** Inside a realm the key pulls towards the castle, or towards the village while sneaking. */
    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        Act act = Act.in(level.dimension());
        if (act == null)
            return InteractionResultHolder.pass(stack);
        if (level instanceof ServerLevel server) {
            RealmSites.point(server, act, player, player.isShiftKeyDown());
            player.getCooldowns().addCooldown(this, 30);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable(getDescriptionId() + ".tooltip").withStyle(ChatFormatting.GRAY));
    }
}
