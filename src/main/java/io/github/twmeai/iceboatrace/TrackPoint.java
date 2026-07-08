package io.github.twmeai.iceboatrace;

import org.bukkit.Location;
import org.bukkit.Server;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;

record TrackPoint(String world, double x, double y, double z, float yaw, float pitch) {
    static TrackPoint from(Location location) {
        World world = location.getWorld();
        return new TrackPoint(
                world == null ? "" : world.getName(),
                location.getX(),
                location.getY(),
                location.getZ(),
                location.getYaw(),
                location.getPitch()
        );
    }

    static TrackPoint fromSection(ConfigurationSection section) {
        if (section == null) {
            return null;
        }
        String world = section.getString("world", "");
        if (world.isBlank()) {
            return null;
        }
        return new TrackPoint(
                world,
                section.getDouble("x"),
                section.getDouble("y"),
                section.getDouble("z"),
                (float) section.getDouble("yaw"),
                (float) section.getDouble("pitch")
        );
    }

    Location toLocation(Server server) {
        World bukkitWorld = server.getWorld(world);
        if (bukkitWorld == null) {
            return null;
        }
        return new Location(bukkitWorld, x, y, z, yaw, pitch);
    }

    boolean isNear(Location location, double radius) {
        World bukkitWorld = location.getWorld();
        if (bukkitWorld == null || !bukkitWorld.getName().equals(world)) {
            return false;
        }
        double dx = location.getX() - x;
        double dy = location.getY() - y;
        double dz = location.getZ() - z;
        return dx * dx + dy * dy + dz * dz <= radius * radius;
    }

    void write(ConfigurationSection section) {
        section.set("world", world);
        section.set("x", x);
        section.set("y", y);
        section.set("z", z);
        section.set("yaw", yaw);
        section.set("pitch", pitch);
    }
}
