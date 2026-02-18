module com.gamedata {
    requires javafx.controls;
    requires javafx.fxml;
    requires javafx.graphics;

    requires jakarta.persistence;
    requires org.hibernate.orm.core;

    requires com.h2database;
    requires com.zaxxer.hikari;

    requires com.fasterxml.jackson.databind;
    requires com.fasterxml.jackson.datatype.jsr310;
    requires com.opencsv;

    requires org.slf4j;
    requires static lombok;
    requires spring.context;
    requires spring.beans;
    requires spring.core;
    requires spring.data.jpa;
    requires spring.data.commons;
    requires spring.orm;
    requires spring.tx;
    requires spring.aop;
    requires spring.jdbc;

    opens com.gamedata to javafx.fxml, spring.core, spring.beans, spring.context;
    opens com.gamedata.config to spring.core, spring.beans, spring.context;
    opens com.gamedata.domain.entity to org.hibernate.orm.core, javafx.base, spring.core;
    opens com.gamedata.domain.dto to com.fasterxml.jackson.databind, javafx.base;
    opens com.gamedata.persistence.repository to spring.core, spring.beans, spring.context, spring.data.jpa, spring.data.commons, spring.aop;
    opens com.gamedata.service to spring.core, spring.beans, spring.context, spring.aop;
    opens com.gamedata.ui to javafx.fxml;
    opens com.gamedata.ui.views to javafx.fxml;
    opens com.gamedata.ui.dialogs to javafx.fxml;
    opens com.gamedata.ui.components to javafx.fxml;

    exports com.gamedata;
    exports com.gamedata.config;
    exports com.gamedata.domain.entity;
    exports com.gamedata.domain.dto;
    exports com.gamedata.service;
    exports com.gamedata.persistence.repository;
    exports com.gamedata.ui;
    exports com.gamedata.ui.views;
    exports com.gamedata.ui.dialogs;
    exports com.gamedata.ui.components;
}
