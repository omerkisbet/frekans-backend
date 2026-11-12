package com.frekans.backend.sos.entity;

public enum EventType {
    SOS_CREATED,
    PEER_CONNECTED,
    RELAY_SENT,
    RELAY_RECEIVED,
    SERVER_UPLOAD_STARTED,
    SERVER_DELIVERED,
    ACK_RECEIVED,
    RELAY_FAILED
}