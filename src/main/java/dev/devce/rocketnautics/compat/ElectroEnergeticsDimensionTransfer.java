package dev.devce.rocketnautics.compat;

import com.mojang.logging.LogUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.server.level.ServerLevel;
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

    /** Capture source plot nodes before Dimensional Sable removes the old plots. */
    public static Set<Object> captureNodes(ServerLevel source, Collection<?> movedSubLevels) {
        try {
            Class<?> companionClass = Class.forName("dev.ryanhcode.sable.companion.SableCompanion");
            Object companion = companionClass.getField("INSTANCE").get(null);
            Method getContaining = companionClass.getMethod("getContaining",
                    net.minecraft.world.level.Level.class, Vec3i.class);
            Method getUniqueId = Class.forName("dev.ryanhcode.sable.companion.SubLevelAccess")
                    .getMethod("getUniqueId");

            Class<?> dataClass = Class.forName("com.george_vi.electroenergetics.simulation.infrastructure.InfrastructureSavedData");
            Object sourceData = dataClass.getMethod("load", ServerLevel.class).invoke(null, source);
            Class<?> nodeClass = Class.forName("com.george_vi.electroenergetics.foundation.nodes.InWorldNode");
            Set<Object> movedPlotIds = new HashSet<>();
            for (Object subLevel : movedSubLevels) movedPlotIds.add(getUniqueId.invoke(subLevel));

            Set<Object> moved = Collections.newSetFromMap(new IdentityHashMap<>());
            for (Object node : (Iterable<?>) dataClass.getMethod("getNodes").invoke(sourceData)) {
                BlockPos pos = (BlockPos) nodeClass.getMethod("sourcePos").invoke(node);
                Object containing = getContaining.invoke(companion, source, pos);
                if (containing != null && movedPlotIds.contains(getUniqueId.invoke(containing))) moved.add(node);
            }
            return moved;
        } catch (ClassNotFoundException ignored) {
            return Collections.emptySet();
        } catch (Throwable error) {
            LOGGER.error("Could not capture Electro Energetics nodes before Sable dimension transfer", error);
            return Collections.emptySet();
        }
    }

    /** Move the previously captured nodes and their complete internal wires. */
    public static void transfer(ServerLevel source, ServerLevel destination, Set<Object> moved) {
        if (moved == null || moved.isEmpty()) return;
        try {
            Class<?> dataClass = Class.forName("com.george_vi.electroenergetics.simulation.infrastructure.InfrastructureSavedData");
            Object sourceData = dataClass.getMethod("load", ServerLevel.class).invoke(null, source);
            Object destinationData = dataClass.getMethod("load", ServerLevel.class).invoke(null, destination);
            Class<?> nodeClass = Class.forName("com.george_vi.electroenergetics.foundation.nodes.InWorldNode");
            Class<?> connectionClass = Class.forName("com.george_vi.electroenergetics.foundation.nodes.InWorldNodeConnection");
            Class<?> wireDataClass = Class.forName("com.george_vi.electroenergetics.simulation.infrastructure.WireData");

            Method getConnections = dataClass.getMethod("getConnections", nodeClass);
            Method getConnectionData = dataClass.getMethod("getConnectionData", connectionClass);
            Method createNode = dataClass.getMethod("createNode", nodeClass);
            Method connect = dataClass.getMethod("connect", nodeClass, nodeClass, wireDataClass);
            Method removeConnection = dataClass.getMethod("removeConnectionNoDrops", connectionClass);
            Method removeNode = dataClass.getMethod("removeNode", nodeClass);

            record Wire(Object connection, Object first, Object second, Object data) {}
            List<Wire> wires = new ArrayList<>();
            Set<Object> seen = new HashSet<>();
            for (Object node : moved) {
                for (Object connection : (Iterable<?>) getConnections.invoke(sourceData, node)) {
                    Object first = connectionClass.getMethod("node1").invoke(connection);
                    Object second = connectionClass.getMethod("node2").invoke(connection);
                    if (!moved.contains(first) || !moved.contains(second) || !seen.add(connection)) continue;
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
