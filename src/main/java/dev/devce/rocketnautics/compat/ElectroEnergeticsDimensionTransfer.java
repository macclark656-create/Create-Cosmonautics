package dev.devce.rocketnautics.compat;

import com.mojang.logging.LogUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;

import java.lang.reflect.Method;
import java.util.*;

/**
 * Optional bridge for Electro Energetics. Its infrastructure data is saved per
 * ServerLevel, while Dimensional Sable moves Sable plots between levels in place.
 */
public final class ElectroEnergeticsDimensionTransfer {
    private static final Logger LOGGER = LogUtils.getLogger();

    private ElectroEnergeticsDimensionTransfer() {}

    public static void transfer(ServerLevel source, ServerLevel destination, Collection<?> movedSubLevels) {
        try {
            Class<?> companionClass = Class.forName("dev.ryanhcode.sable.companion.SableCompanion");
            Object companion = companionClass.getField("INSTANCE").get(null);
            Method getContaining = companionClass.getMethod("getContaining", net.minecraft.world.level.Level.class, Vec3i.class);

            Class<?> dataClass = Class.forName("com.george_vi.electroenergetics.simulation.infrastructure.InfrastructureSavedData");
            Method load = dataClass.getMethod("load", ServerLevel.class);
            Object sourceData = load.invoke(null, source);
            Object destinationData = load.invoke(null, destination);

            Method getNodes = dataClass.getMethod("getNodes");
            Method getConnections = null;
            Method getConnectionData = null;
            Method createNode = dataClass.getMethod("createNode", Class.forName("com.george_vi.electroenergetics.foundation.nodes.InWorldNode"));
            Method connect = null;
            Method removeConnection = null;
            Method removeNode = null;

            Class<?> nodeClass = Class.forName("com.george_vi.electroenergetics.foundation.nodes.InWorldNode");
            Class<?> connectionClass = Class.forName("com.george_vi.electroenergetics.foundation.nodes.InWorldNodeConnection");
            getConnections = dataClass.getMethod("getConnections", nodeClass);
            getConnectionData = dataClass.getMethod("getConnectionData", connectionClass);
            connect = dataClass.getMethod("connect", nodeClass, nodeClass,
                    Class.forName("com.george_vi.electroenergetics.simulation.infrastructure.WireData"));
            removeConnection = dataClass.getMethod("removeConnectionNoDrops", connectionClass);
            removeNode = dataClass.getMethod("removeNode", nodeClass);

            Set<Object> movedPlotIds = new HashSet<>();
            Method getUniqueId = Class.forName("dev.ryanhcode.sable.companion.SubLevelAccess").getMethod("getUniqueId");
            for (Object subLevel : movedSubLevels) movedPlotIds.add(getUniqueId.invoke(subLevel));

            Set<Object> moved = Collections.newSetFromMap(new IdentityHashMap<>());
            for (Object node : (Iterable<?>) getNodes.invoke(sourceData)) {
                BlockPos pos = (BlockPos) nodeClass.getMethod("sourcePos").invoke(node);
                Object containing = getContaining.invoke(companion, source, pos);
                if (containing != null && movedPlotIds.contains(getUniqueId.invoke(containing))) moved.add(node);
            }
            if (moved.isEmpty()) return;

            // Only migrate complete connections whose two endpoints are in the moved plots.
            record Wire(Object connection, Object first, Object second, Object data) {}
            List<Wire> wires = new ArrayList<>();
            Set<String> seen = new HashSet<>();
            for (Object node : moved) {
                for (Object connection : (Iterable<?>) getConnections.invoke(sourceData, node)) {
                    Object first = connectionClass.getMethod("node1").invoke(connection);
                    Object second = connectionClass.getMethod("node2").invoke(connection);
                    if (!moved.contains(first) || !moved.contains(second)) continue;
                    String key = System.identityHashCode(first) < System.identityHashCode(second)
                            ? System.identityHashCode(first) + ":" + System.identityHashCode(second)
                            : System.identityHashCode(second) + ":" + System.identityHashCode(first);
                    if (!seen.add(key)) continue;
                    Object wireData = getConnectionData.invoke(sourceData, connection);
                    if (wireData != null) wires.add(new Wire(connection, first, second, wireData));
                }
            }

            for (Object node : moved) createNode.invoke(destinationData, node);
            for (Wire wire : wires) connect.invoke(destinationData, wire.first(), wire.second(), wire.data());
            for (Wire wire : wires) removeConnection.invoke(sourceData, wire.connection());
            for (Object node : moved) removeNode.invoke(sourceData, node);

            LOGGER.info("Moved {} Electro Energetics nodes and {} wires from {} to {} with Sable sub-levels",
                    moved.size(), wires.size(), source.dimension().location(), destination.dimension().location());
        } catch (ClassNotFoundException ignored) {
            // Electro Energetics is optional.
        } catch (Throwable error) {
            LOGGER.error("Could not transfer Electro Energetics infrastructure with Dimensional Sable sub-levels",
                    error);
        }
    }
}
