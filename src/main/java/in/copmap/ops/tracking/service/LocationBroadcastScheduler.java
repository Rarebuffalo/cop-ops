package in.copmap.ops.tracking.service;

import in.copmap.ops.tracking.dto.OfficerLocation;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Scheduled task that reads all active officer locations from Redis
 * and broadcasts them to WebSocket subscribers every 5 seconds.
 *
 * WebSocket topic: /topic/station/{stationId}/locations
 *
 * Because we store locations per-officer (not per-station) in Redis,
 * we do a wildcard scan for keys matching "location:*" and push all
 * active officers to each subscribed station. The frontend filters
 * by station client-side (or we can group by station here).
 *
 * For a real production system you'd also maintain a
 * "active-officers:{stationId}" set in Redis for O(1) fan-out.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class LocationBroadcastScheduler {

    private static final String LOCATION_KEY_PATTERN = "location:*";

    private final RedisTemplate<String, Object> redisTemplate;
    private final SimpMessagingTemplate         messagingTemplate;

    @Scheduled(fixedDelay = 5000)  // every 5 seconds
    public void broadcastLocations() {
        try {
            Set<String> keys = redisTemplate.keys(LOCATION_KEY_PATTERN);
            if (keys == null || keys.isEmpty()) return;

            List<Object> rawValues = redisTemplate.opsForValue().multiGet(keys);
            if (rawValues == null) return;

            List<OfficerLocation> locations = new ArrayList<>();
            for (Object raw : rawValues) {
                if (raw instanceof OfficerLocation loc) {
                    locations.add(loc);
                }
            }

            if (!locations.isEmpty()) {
                // Broadcast to all monitoring clients
                // Frontend subscribes to /topic/locations to get all active officers
                messagingTemplate.convertAndSend("/topic/locations", locations);
                log.debug("Broadcast {} officer locations via WebSocket", locations.size());
            }
        } catch (Exception e) {
            log.error("Error broadcasting locations: {}", e.getMessage());
        }
    }
}
