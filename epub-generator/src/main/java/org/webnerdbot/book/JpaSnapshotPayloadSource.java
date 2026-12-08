package org.webnerdbot.book;

import java.util.List;
import java.util.Objects;

import org.springframework.transaction.annotation.Transactional;

import jakarta.persistence.EntityManager;

/**
 * Reads {@code generate_snapshots.payload} by {@code snapshot_key}. Does not read canonical books or chapter rows.
 * Registered from {@link org.webnerdbot.config.SnapshotPayloadAutoConfiguration} so
 * {@code @ConditionalOnBean(DataSource)} is evaluated after JDBC autoconfiguration (component {@code @Service}
 * conditions run too early).
 */
public class JpaSnapshotPayloadSource implements SnapshotPayloadSource {

    private final EntityManager entityManager;

    /**
     * @param entityManager
     *            JPA entity manager for the shared Postgres catalog
     */
    public JpaSnapshotPayloadSource( EntityManager entityManager ) {
        this.entityManager = Objects.requireNonNull( entityManager, "entityManager" );
    }

    @Override
    @Transactional(readOnly = true)
    public String findPayload( String snapshotKey ) {
        if ( snapshotKey == null || snapshotKey.isBlank() ) {
            return null;
        }
        @SuppressWarnings("unchecked")
        List<Object> rows = entityManager
                .createNativeQuery(
                        "SELECT cast(payload AS text) FROM generate_snapshots WHERE snapshot_key = :snapshotKey" )
                .setParameter( "snapshotKey", snapshotKey ).setMaxResults( 1 ).getResultList();
        if ( rows.isEmpty() || rows.get( 0 ) == null ) {
            return null;
        }
        return rows.get( 0 ).toString();
    }
}
