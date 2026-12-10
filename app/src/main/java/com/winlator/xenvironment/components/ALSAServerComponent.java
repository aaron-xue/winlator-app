package com.winlator.xenvironment.components;

import com.winlator.alsaserver.ALSAClient;
import com.winlator.alsaserver.ALSAClientConnectionHandler;
import com.winlator.alsaserver.ALSARequestHandler;
import com.winlator.xconnector.ConnectedClient;
import com.winlator.xconnector.UnixSocketConfig;
import com.winlator.xconnector.XConnectorEpoll;
import com.winlator.xenvironment.EnvironmentComponent;

import java.util.ArrayList;
import java.util.List;

public class ALSAServerComponent extends EnvironmentComponent {
    private XConnectorEpoll connector;
    private final UnixSocketConfig socketConfig;
    private final ALSAClient.Options options;

    public ALSAServerComponent(UnixSocketConfig socketConfig, ALSAClient.Options options) {
        this.socketConfig = socketConfig;
        this.options = options;
    }

    @Override
    public void start() {
        if (connector != null) return;
        ALSAClient.assignFramesPerBuffer(environment.getContext());
        connector = new XConnectorEpoll(socketConfig, new ALSAClientConnectionHandler(options), new ALSARequestHandler());
        connector.setMultithreadedClients(true);
        connector.start();
    }

    @Override
    public void stop() {
        if (connector != null) {
            connector.destroy();
            connector = null;
        }
    }

    // 锁屏时暂停并清空所有 AudioTrack 缓冲，避免游戏音频进程冻结后缓冲仍在播放
    @Override
    public void onPause() {
        for (ALSAClient client : getALSAclients()) {
            client.pause();
            client.drain();
        }
    }

    @Override
    public void onResume() {
        for (ALSAClient client : getALSAclients()) client.start();
    }

    private List<ALSAClient> getALSAclients() {
        ArrayList<ALSAClient> result = new ArrayList<>();
        if (connector == null) return result;
        for (ConnectedClient client : new ArrayList<>(connector.getClients())) {
            Object tag = client.getTag();
            if (tag instanceof ALSAClient) result.add((ALSAClient)tag);
        }
        return result;
    }
}
