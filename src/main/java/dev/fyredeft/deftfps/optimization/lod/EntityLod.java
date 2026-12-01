package dev.fyredeft.deftfps.optimization.lod;

import dev.fyredeft.deftfps.config.DeftFpsConfig;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.ExperienceOrbEntity;

/**
 * Conservative entity LOD policy.
 * Only low-priority dropped items and experience orbs are distance-culled.
 * Players, living entities, projectiles, vehicles and block entities are untouched.
 */
public final class EntityLod {
    private EntityLod() { }

    public static boolean shouldCull(Entity entity, double cameraX, double cameraY, double cameraZ) {
        if (!DeftFpsConfig.entityLodEnabled() || entity == null) return false;
        if (!(entity instanceof ItemEntity) && !(entity instanceof ExperienceOrbEntity)) return false;

        double dx = entity.getX() - cameraX;
        double dy = entity.getY() - cameraY;
        double dz = entity.getZ() - cameraZ;
        double distance = DeftFpsConfig.entityLodDistance();
        // Cheap axis-aligned rejection avoids three multiplies and two additions
        // for entities that are clearly outside the configured radius.
        if (Math.abs(dx) > distance || Math.abs(dy) > distance || Math.abs(dz) > distance) {
            return true;
        }
        return dx * dx + dy * dy + dz * dz > DeftFpsConfig.entityLodDistanceSquared();
    }
}
