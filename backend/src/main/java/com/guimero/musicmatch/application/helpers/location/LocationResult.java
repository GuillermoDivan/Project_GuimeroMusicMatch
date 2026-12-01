package com.guimero.musicmatch.application.helpers.location;

// El conflicto es un resultado: la limpieza de caducidad se confirma antes de mapear HTTP412.
public record LocationResult(LocationStatus status, String etag, boolean conflict) {}
