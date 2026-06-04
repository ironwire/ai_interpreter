package com.interpreter.config;

import com.interpreter.websocket.InterpreterWsHandler;
import com.interpreter.websocket.PracticeWsHandler;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;

@Configuration
@EnableWebSocket
public class WebSocketConfig implements WebSocketConfigurer {

    @Autowired
    private InterpreterWsHandler interpreterWsHandler;

    @Autowired
    private PracticeWsHandler practiceWsHandler;

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        // 开发阶段放开跨域；生产环境改为前端实际域名
        registry.addHandler(interpreterWsHandler, "/ws/interpret")
                .setAllowedOrigins("*");
        registry.addHandler(practiceWsHandler, "/ws/practice")
                .setAllowedOrigins("*");
    }
}
