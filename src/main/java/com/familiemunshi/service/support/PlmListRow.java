package com.familiemunshi.service.support;

import java.util.UUID;

/** A row of a drag-and-drop ordered PLM grid. Lombok getters/setters on the DAO satisfy it. */
public interface PlmListRow {

    UUID getId();

    int getPosition();

    void setPosition(int position);
}
