package in.copmap.ops.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;

/**
 * WebSocket config using STOMP over SockJS.
 *
 * Connection endpoint : ws://host/ws
 * Subscribe to topics : /topic/station/{stationId}/locations
 *                       /topic/station/{stationId}/alerts
 * Send messages to    : /app/... (server-side @MessageMapping handlers if needed)
 *
 * The live location broadcaster uses SimpMessagingTemplate to push
 * directly to topics — it does NOT need an @MessageMapping handler.
 */
@Configuration
@EnableWebSocketMessageBroker
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {

    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        registry
            .addEndpoint("/ws")
            .setAllowedOriginPatterns("*")
            .withSockJS();
    }

    @Override
    public void configureMessageBroker(MessageBrokerRegistry registry) {
        // In-memory broker for topic subscriptions
        registry.enableSimpleBroker("/topic");
        // Prefix for client-to-server @MessageMapping methods
        registry.setApplicationDestinationPrefixes("/app");
    }
}
