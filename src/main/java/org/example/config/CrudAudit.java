package org.example.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.hibernate.boot.Metadata;
import org.hibernate.engine.spi.SessionFactoryImplementor;
import org.hibernate.event.service.spi.EventListenerRegistry;
import org.hibernate.event.spi.AbstractEvent;
import org.hibernate.event.spi.EventType;
import org.hibernate.event.spi.PostCommitDeleteEventListener;
import org.hibernate.event.spi.PostCommitInsertEventListener;
import org.hibernate.event.spi.PostCommitUpdateEventListener;
import org.hibernate.event.spi.PostDeleteEvent;
import org.hibernate.event.spi.PostInsertEvent;
import org.hibernate.event.spi.PostUpdateEvent;
import org.hibernate.integrator.spi.Integrator;
import org.hibernate.jpa.boot.spi.IntegratorProvider;
import org.hibernate.persister.entity.EntityPersister;
import org.hibernate.proxy.HibernateProxy;
import org.hibernate.service.spi.SessionFactoryServiceRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.orm.jpa.HibernatePropertiesCustomizer;
import org.springframework.context.annotation.Profile;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import javax.persistence.Table;
import java.util.Collections;
import java.util.Map;

@Component
@Profile("elk")
public class CrudAudit implements HibernatePropertiesCustomizer, Integrator,
        PostCommitInsertEventListener, PostCommitUpdateEventListener, PostCommitDeleteEventListener {
    private static final Logger LOGGER = LoggerFactory.getLogger("audit.crud");
    private static final ObjectMapper JSON = new ObjectMapper();

    @Override
    public void customize(Map<String, Object> properties) {
        properties.put("hibernate.integrator_provider", (IntegratorProvider) () -> Collections.singletonList(this));
    }

    @Override
    public void integrate(Metadata metadata, SessionFactoryImplementor factory, SessionFactoryServiceRegistry services) {
        EventListenerRegistry registry = services.getService(EventListenerRegistry.class);
        registry.appendListeners(EventType.POST_COMMIT_INSERT, this);
        registry.appendListeners(EventType.POST_COMMIT_UPDATE, this);
        registry.appendListeners(EventType.POST_COMMIT_DELETE, this);
    }

    @Override
    public void disintegrate(SessionFactoryImplementor factory, SessionFactoryServiceRegistry services) {
    }

    @Override
    public boolean requiresPostCommitHanding(EntityPersister persister) {
        return tableFor(persister) != null;
    }

    @Override
    public void onPostInsert(PostInsertEvent event) {
        write("create", event.getId(), event.getPersister(), event, null, event.getState());
    }

    @Override
    public void onPostUpdate(PostUpdateEvent event) {
        write("update", event.getId(), event.getPersister(), event, event.getOldState(), event.getState());
    }

    @Override
    public void onPostDelete(PostDeleteEvent event) {
        write("delete", event.getId(), event.getPersister(), event, event.getDeletedState(), null);
    }

    @Override
    public void onPostInsertCommitFailed(PostInsertEvent event) {
    }

    @Override
    public void onPostUpdateCommitFailed(PostUpdateEvent event) {
    }

    @Override
    public void onPostDeleteCommitFailed(PostDeleteEvent event) {
    }

    private void write(String action, Object id, EntityPersister persister, AbstractEvent event,
                       Object[] oldState, Object[] newState) {
        Table table = tableFor(persister);
        if (table == null || !LOGGER.isInfoEnabled()) {
            return;
        }

        ObjectNode entry = JSON.createObjectNode();
        entry.put("table", table.name());
        entry.set("record_id", JSON.valueToTree(id));
        entry.put("action", action);
        Authentication actor = SecurityContextHolder.getContext().getAuthentication();
        if (actor != null && actor.isAuthenticated() && !(actor instanceof AnonymousAuthenticationToken)) {
            entry.put("actor", actor.getName());
        }
        entry.set("before", snapshot(persister, event, oldState));
        entry.set("after", snapshot(persister, event, newState));
        LOGGER.info("{}", entry);
    }

    private Table tableFor(EntityPersister persister) {
        Class<?> entityType = persister.getMappedClass();
        return entityType.getAnnotation(Table.class);
    }

    private ObjectNode snapshot(EntityPersister persister, AbstractEvent event, Object[] state) {
        if (state == null) {
            return null;
        }
        ObjectNode snapshot = JSON.createObjectNode();
        String[] names = persister.getPropertyNames();
        for (int index = 0; index < names.length; index++) {
            String name = names[index];
            if ("envInfo".equals(name) || persister.getPropertyTypes()[index].isCollectionType()) {
                continue;
            }
            Object value = state[index];
            if (value instanceof HibernateProxy) {
                value = ((HibernateProxy) value).getHibernateLazyInitializer().getInternalIdentifier();
            } else if (value != null && persister.getPropertyTypes()[index].isEntityType()) {
                value = event.getSession().getEntityPersister(null, value).getIdentifier(value, event.getSession());
            }
            if (value instanceof java.util.Date) {
                value = java.time.Instant.ofEpochMilli(((java.util.Date) value).getTime()).toString();
            }
            if (value == null || value instanceof String || value instanceof Number || value instanceof Boolean) {
                snapshot.set(name, JSON.valueToTree(value));
            }
        }
        return snapshot;
    }
}
