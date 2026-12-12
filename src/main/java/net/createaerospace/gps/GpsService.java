package net.createaerospace.gps;

import net.createaerospace.Spacecraft;
import net.createaerospace.api.AerospaceApi;
import net.createaerospace.orbit.Satellite;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;

/** GPS from the satellites in orbit: a fix needs four active GPS satellites above the horizon of the ground station. */
public final class GpsService {
    public static final int REQUIRED = 4;
    /** The payload data key with the dimension the satellite was launched from; GPS serves the Overworld. */
    public static final String DIMENSION = "LaunchDimension";

    private GpsService() { }

    /** Inside the Overworld map of CAE: longitude ±180°, latitude ±89°. */
    public static boolean inCoverageArea(Level level, BlockPos pos) {
        return level.dimension() == Level.OVERWORLD && Math.abs(pos.getX() + .5) < 180_000 && Math.abs(pos.getZ() + .5) < 89_000;
    }

    /** Active GPS satellites launched from the Overworld that are above the horizon of {@code receiver}. */
    public static int visible(ServerLevel level, BlockPos receiver) {
        if (!inCoverageArea(level, receiver)) {
            return 0;
        }
        var server = level.getServer();
        int count = 0;
        for (var satellite : AerospaceApi.satellites(server, Spacecraft.GPS_PAYLOAD)) {
            if (satellite.mode() != Satellite.STANDBY && Level.OVERWORLD.location().toString().equals(satellite.data().getString(DIMENSION))
                    && AerospaceApi.elevation(server, satellite.id(), receiver).orElse(-90d) > 0) {
                count++;
            }
        }
        return count;
    }
}
