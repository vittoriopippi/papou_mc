package com.giulio.papouhud.mixin;

import java.util.Set;

import com.giulio.papouhud.GolemSorting;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.core.GlobalPos;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.behavior.TransportItemsBetweenContainers;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * I copper golem vanno dritti alla cassa che ha gia' l'oggetto (vedi GolemSorting): fra le casse che il
 * gioco accetterebbe, scarta le altre finche' una cosi' esiste.
 */
@Mixin(TransportItemsBetweenContainers.class)
abstract class TransportItemsBetweenContainersMixin {
	@ModifyReturnValue(method = "isTargetValidToPick", at = @At("RETURN"))
	private TransportItemsBetweenContainers.TransportItemTarget papouhud$matchingChestFirst(
			TransportItemsBetweenContainers.TransportItemTarget target, PathfinderMob mob, Level level,
			BlockEntity blockEntity, Set<GlobalPos> visited, Set<GlobalPos> unreachable, AABB area) {
		if (target == null || GolemSorting.keep(mob, level, target.pos(), target.container(), visited, unreachable, area)) {
			return target;
		}
		return null;
	}
}
