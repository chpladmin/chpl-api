package gov.healthit.chpl.sharedstore;

import java.time.LocalDateTime;
import java.util.List;
import java.util.function.Supplier;

import org.springframework.beans.factory.annotation.Autowired;

import lombok.extern.log4j.Log4j2;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

@Log4j2(topic = "sharedDataStoreLogger")
public abstract class SharedStoreProvider<K, V> {
    public static final Integer UNLIMITED = -1;
    public static final Integer MAX_JSON_LENGTH = 200;

    protected SharedStoreDAO sharedStoreDAO;
    private JsonMapper mapper;

    @Autowired
    public SharedStoreProvider(SharedStoreDAO sharedStoreDAO) {
        this.sharedStoreDAO = sharedStoreDAO;
        this.mapper = JsonMapper.builder()
                .disable(DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES)
                .build();
    }

    protected abstract String getDomain();
    protected abstract Class<V> getClazz();
    protected abstract V getFromJson(String json) throws JacksonException;
    protected abstract Integer getTimeToLive();

    public boolean containsKey(K key) {
        return sharedStoreDAO.get(getDomain(), key.toString()) != null;
    }

    public V get(K key, Supplier<V> s) {
        SharedStore data = sharedStoreDAO.get(getDomain(), key.toString());
        V obj = null;
        if (data != null && !isExpired(data)) {
            try {
                LOGGER.info("Retreived from shared data: {} {}", getDomain(), key.toString());
                obj = getFromJson(data.getValue());
            } catch (JacksonException e) {
                LOGGER.error("Could not create object from JSON: {} {}", getDomain(), data.getValue().substring(0, Math.min(data.getValue().length(), MAX_JSON_LENGTH)), e);
            }

        } else {
            obj = s.get();
            if (obj != null) {
                put(key, obj);
                LOGGER.info("Retreived from supplier: {} {}", getDomain(), key.toString());
            } else {
                LOGGER.info("Supplier value for: {} {} was null and will not go into the shared store.", getDomain(), key.toString());
            }
        }
        return obj;
    }

    public void put(K key, V value) {
        if (containsKey(key)) {
            remove(key);
        }

        try {
            sharedStoreDAO.add(SharedStore.builder()
                    .domain(getDomain())
                    .key(key.toString())
                    .value(mapper.writeValueAsString(value))
                    .build());
        } catch (JacksonException e) {
            LOGGER.error("Could not write object to JSON: {} {}", getDomain(), key.toString(), e);
        }
    }

    public void remove(K key) {
        sharedStoreDAO.remove(getDomain(), key.toString());
        LOGGER.info("Removed from store: {} {}", getDomain(), key.toString());
    }

    public void remove(List<K> keys) {
        List<String> convertedKeys = keys.stream()
                .map(key -> key.toString())
                .toList();

        sharedStoreDAO.remove(getDomain(), convertedKeys);
        LOGGER.info("Removed from store: {} {}", getDomain(), keys.toString());
    }

    public void removeAll() {
        sharedStoreDAO.removeByDomain(getDomain());
        LOGGER.info("**** REMOVED ALL {} ****", getDomain());
    }

    protected boolean isExpired(SharedStore sharedData) {
        if (getTimeToLive().equals(UNLIMITED)) {
            return false;
        } else {
            return sharedData.getPutDate().plusHours(getTimeToLive()).isBefore(LocalDateTime.now());
        }
    }

    protected ObjectMapper getMapper() {
        return this.mapper;
    }
}
