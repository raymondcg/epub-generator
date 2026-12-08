package org.webnerdbot.config;

import javax.sql.DataSource;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.hibernate.autoconfigure.HibernateJpaAutoConfiguration;
import org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.webnerdbot.book.JpaSnapshotPayloadSource;
import org.webnerdbot.book.SnapshotPayloadSource;

import jakarta.persistence.EntityManager;

/**
 * Single {@link SnapshotPayloadSource}: Postgres when JDBC is present, otherwise empty (Surefire excludes DataSource).
 */
@AutoConfiguration(after = { DataSourceAutoConfiguration.class, HibernateJpaAutoConfiguration.class })
@ConditionalOnClass(EntityManager.class)
public class SnapshotPayloadAutoConfiguration {

    /**
     * @param entityManager
     *            shared persistence context
     * @return snapshot payload source backed by {@code generate_snapshots}
     */
    @Bean
    @ConditionalOnBean(DataSource.class)
    public SnapshotPayloadSource jpaSnapshotPayloadSource( EntityManager entityManager ) {
        return new JpaSnapshotPayloadSource( entityManager );
    }

    /**
     * @return empty source used when JDBC autoconfiguration is excluded
     */
    @Bean
    @ConditionalOnMissingBean(DataSource.class)
    public SnapshotPayloadSource emptySnapshotPayloadSource() {
        return snapshotKey -> null;
    }
}
