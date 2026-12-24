package org.webnerdbot.logging;

import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * DEBUG entry/exit and TRACE argument dumps for application methods.
 */
@Aspect
@Component
public class LoggingAspect {

    private static final Logger LOGGER = LoggerFactory.getLogger( LoggingAspect.class );

    /**
     * @param joinPoint
     *            intercepted call
     * @return method result
     * @throws Throwable
     *             propagated from the target
     */
    @Around("execution(public * org.webnerdbot..*(..))" + " && !within(org.webnerdbot.logging..*)"
            + " && !within(org.webnerdbot.persistence..*)" + " && !within(org.webnerdbot.model..*)"
            + " && !within(org.webnerdbot.metrics..*)" + " && !within(org.webnerdbot.Application)")
    public Object logCall( ProceedingJoinPoint joinPoint ) throws Throwable {
        String type = joinPoint.getSignature().getDeclaringType().getSimpleName();
        String method = joinPoint.getSignature().getName();
        if ( LOGGER.isTraceEnabled() ) {
            LOGGER.trace( "{}.{} args=[{}]", type, method, LogRedactor.renderArgs( joinPoint.getArgs() ) );
        } else if ( LOGGER.isDebugEnabled() ) {
            LOGGER.debug( "{}.{} enter", type, method );
        }
        long started = System.nanoTime();
        try {
            Object result = joinPoint.proceed();
            long elapsedMs = ( System.nanoTime() - started ) / 1_000_000L;
            if ( LOGGER.isTraceEnabled() ) {
                LOGGER.trace( "{}.{} exit durationMs={} result={}", type, method, elapsedMs,
                        LogRedactor.render( result ) );
            } else if ( LOGGER.isDebugEnabled() ) {
                LOGGER.debug( "{}.{} exit durationMs={}", type, method, elapsedMs );
            }
            return result;
        } catch ( Throwable ex ) {
            if ( LOGGER.isDebugEnabled() ) {
                LOGGER.debug( "{}.{} failed durationMs={}", type, method,
                        ( System.nanoTime() - started ) / 1_000_000L );
            }
            throw ex;
        }
    }
}
