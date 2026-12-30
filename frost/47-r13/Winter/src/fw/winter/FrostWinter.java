package fw.winter;

import com.momosoftworks.coldsweat.api.event.common.temperautre.TempModifierEvent;
import com.momosoftworks.coldsweat.api.temperature.modifier.compat.StormTempModifier;
import com.momosoftworks.coldsweat.api.util.Temperature;
import com.momosoftworks.coldsweat.api.util.Temperature.Trait;
import com.momosoftworks.coldsweat.api.util.Temperature.Units;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import weather2.ServerTickHandler;
import weather2.weathersystem.storm.WeatherObjectParticleStorm;
import weather2.weathersystem.storm.WeatherObjectParticleStorm.StormType;

@Mod("frostwinter")
public final class FrostWinter {
    public static final double MAX_CHILL_C = 18.0;

    public FrostWinter() {
        NeoForge.EVENT_BUS.addListener(FrostWinter::blizzard);
    }

    // Replace the existing Weather2 modifier in its original slot. Applying a second
    // modifier here would count the storm twice and bypass some sources of warmth.
    private static void blizzard(TempModifierEvent.Calculate.Pre event) {
        if (event.getTrait() != Trait.WORLD || !(event.getModifier() instanceof StormTempModifier)
                || !(event.getEntity() instanceof ServerPlayer player)) return;
        ServerLevel level = player.serverLevel();
        var weather = ServerTickHandler.getWeatherManagerFor(level);
        if (weather == null) {
            event.setFunction(t -> t);
            event.setCanceled(true);
            return;
        }
        double strongest = 0;
        for (var object : weather.getStormObjects()) {
            if (!(object instanceof WeatherObjectParticleStorm storm) || storm.isDead
                    || storm.getType() != StormType.SNOWSTORM || storm.pos == null || storm.getSize() <= 0) continue;
            // Use the horizontal footprint, as in the atlas storm-warning skill.
            double dist = Math.hypot(storm.pos.x - player.getX(), storm.pos.z - player.getZ());
            if (dist >= storm.getSize()) continue;
            double power = storm.getIntensity();
            if (!Double.isFinite(power)) continue;
            strongest = Math.max(strongest, Math.min(1, power) * (1 - dist / storm.getSize()));
        }
        if (strongest <= 0) return; // Normal weather and other storm types stay native.
        BlockPos at = BlockPos.containing(player.getEyePosition());
        double chill = Temperature.convert(MAX_CHILL_C * strongest * exposure(level, at), Units.C, Units.MC, false);
        // Retain the native background wind term right across the boundary:
        // a weak or distant snowstorm must never make outdoors warmer.
        double wind = weather.getWindManager().getWindSpeedPositional(player.blockPosition()) / 5.0f;
        event.setFunction(t -> t - wind - chill);
        event.setCanceled(true);
    }

    // A real roof shields against the blizzard. A narrow awning still admits
    // wind from its open sides. Never force-load a neighbouring chunk.
    private static double exposure(ServerLevel level, BlockPos at) {
        if (!roof(level, at)) return 1.0;
        int open = 0;
        for (var direction : net.minecraft.core.Direction.Plane.HORIZONTAL)
            if (!roof(level, at.relative(direction))) ++open;
        return open * 0.125;
    }

    private static boolean roof(ServerLevel level, BlockPos at) {
        return level.getChunkSource().hasChunk(at.getX() >> 4, at.getZ() >> 4)
                && level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, at.getX(), at.getZ()) > at.getY();
    }
}
