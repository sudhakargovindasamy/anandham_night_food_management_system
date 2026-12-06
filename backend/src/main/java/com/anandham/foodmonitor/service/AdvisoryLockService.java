package com.anandham.foodmonitor.service;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.sql.Connection;
import java.sql.PreparedStatement;
import org.hibernate.Session;
import org.springframework.stereotype.Component;

@Component
public class AdvisoryLockService {

    @PersistenceContext
    private EntityManager entityManager;

    public void acquireTransactionLock(long lockKey) {
        Session session = entityManager.unwrap(Session.class);
        boolean isPostgres = session.doReturningWork((Connection conn) ->
                conn.getMetaData().getDatabaseProductName().toLowerCase().contains("postgresql"));

        if (isPostgres) {
            session.doWork(connection -> {
                try (PreparedStatement stmt = connection.prepareStatement("SELECT pg_advisory_xact_lock(?)")) {
                    stmt.setLong(1, lockKey);
                    stmt.execute();
                }
            });
        }
    }
}
