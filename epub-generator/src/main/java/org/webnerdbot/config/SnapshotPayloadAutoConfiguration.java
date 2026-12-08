package org.webnerdbot.config;

import javax.sql.DataSource;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.hibernate.autoconfigure.HibernateJpaAutoConfiguration;
import org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.transaction.annotation.Transactional;
import org.webnerdbot.book.JpaSnapshotPayloadSource;
import org.webnerdbot.book.SnapshotPayloadSource;

import jakarta.persistence.EntityManager;

/**
 * Wires the Postgres snapshot reader after DataSource/JPA autoconfiguration so the bean is not skipped.
 */
@AutoConfiguration(after = {DataSourceAutoConfiguration.class, HibernateJpaAutoConfiguration.class})
@ConditionalOnClass(EntityManager.class)
@ConditionalOnBean(DataSource.class)
public class SnapshotPayloadAutoConfiguration {

    /**
     * @param entityManager
     *            shared persistence context
     * @return snapshot payload source backed by {@code generate_snapshots}
     */
    @Bean
    public SnapshotPayloadSource jpaSnapshotPayloadSource( EntityManager entityManager ) {
        JpaSnapshotPayloadSource source = new JpaSnapshotPayloadSource( entityManager );
        return new TransactionalSnapshotPayloadSource( source );
    }

    /**
     * Applies {@code @Transactional(readOnly=true)} around native reads when the source is not a Spring proxy.
     */
    static final class TransactionalSnapshotPayloadSource implements SnapshotPayloadSource {

        private final JpaSnapshotPayloadSource delegate;

        TransactionalSnapshotPayloadSource( JpaSnapshotPayloadSource delegate ) {
            this.delegate = delegate;
        }

        @Override
        @Transactional(readOnly = true)
        public String findPayload( String snapshotKey ) {
            return delegate.findPayload( snapshotKey );
        }
    }
}
