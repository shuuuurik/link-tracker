package backend.academy.linktracker.scrapper.util;

import java.util.ArrayList;
import java.util.List;
import lombok.experimental.UtilityClass;

/**
 * Утилита для разбивки коллекций на подсписки.
 * Используется планировщиком для распределения батчей URL по потокам.
 */
@UtilityClass
public class ListPartitioner {

    /**
     * Разбивает список на {@code count} подсписков примерно равного размера.
     *
     * <p>Пример: список из 7 элементов при {@code count = 3} даст подсписки [3, 2, 2].
     * Если элементов меньше чем {@code count} - создаётся столько подсписков,
     * сколько есть элементов (каждый подсписок из одного элемента).
     * Порядок элементов сохраняется.
     *
     * @param list  исходный список
     * @param count желаемое количество частей
     * @param <T>   тип элементов списка
     * @return список подсписков; никогда не содержит пустых частей
     */
    public static <T> List<List<T>> partition(List<T> list, int count) {
        if (list.isEmpty()) return List.of();

        int actualCount = Math.min(count, list.size());
        List<List<T>> result = new ArrayList<>(actualCount);

        int size = list.size();
        int baseSize = size / actualCount;
        int remainder = size % actualCount;

        int from = 0;
        for (int i = 0; i < actualCount; i++) {
            int partSize = baseSize + (i < remainder ? 1 : 0);
            result.add(list.subList(from, from + partSize));
            from += partSize;
        }

        return result;
    }
}
