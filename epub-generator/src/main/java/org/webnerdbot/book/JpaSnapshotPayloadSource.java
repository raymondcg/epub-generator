package org.webnerdbot.book;

import java.util.List;

import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

/**
 * Reads {@code generate_snapshots.payload} by {@code snapshot_key}. Does not read canonical books or chapter rows.
 */
@Service
@ConditionalOnBean(javax.sql.DataSource.class)
public class JpaSnapshotPayloadSource implements SnapshotPayloadSource {

    @PersistenceContext
    private EntityManager entityManager;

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
