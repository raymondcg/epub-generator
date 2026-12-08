package org.webnerdbot.book;

/**
 * Loads a generate snapshot payload by the id the orchestrator passed to this service.
 */
public interface SnapshotPayloadSource {

    /**
     * @param snapshotKey
     *            snapshot id, including temp-style ids
     * @return JSON payload, or null when no row exists
     */
    String findPayload( String snapshotKey );
}
