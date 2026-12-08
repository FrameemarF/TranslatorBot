package org.translatorBot.Config;

import java.util.List;
import java.util.Optional;

/**
 * Объединяет несколько источников конфигурации по приоритету.
 * <p>
 * Источники опрашиваются по порядку, побеждает первое найденное значение.
 * Обычно первым идёт окружение, вторым — файл свойств.
 */
public class CompositeConfigSource implements ConfigSource {

    /** Источники в порядке приоритета. */
    private final List<ConfigSource> sources;

    /**
     * @param sources источники в порядке приоритета
     */
    public CompositeConfigSource(List<ConfigSource> sources) {
        this.sources = List.copyOf(sources);
    }

    /** {@inheritDoc} */
    @Override
    public Optional<String> find(String key) {
        for (ConfigSource source : sources) {
            Optional<String> value = source.find(key);
            if (value.isPresent()) {
                return value;
            }
        }
        return Optional.empty();
    }
}
