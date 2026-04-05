package backend.academy.linktracker.scrapper.service;

import static org.assertj.core.api.Assertions.assertThat;

import backend.academy.linktracker.scrapper.util.ListPartitioner;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Тесты утилиты разбивки списка на подсписки */
public class ListPartitionerTest {

    @Test
    void evenDivision_returnsEqualParts() {
        var result = ListPartitioner.partition(List.of(1, 2, 3, 4), 2);

        assertThat(result).hasSize(2);
        assertThat(result.get(0)).containsExactly(1, 2);
        assertThat(result.get(1)).containsExactly(3, 4);
    }

    @Test
    void unevenDivision_firstPartsLarger() {
        // 7 элементов на 3 части => [3, 2, 2]
        var result = ListPartitioner.partition(List.of(1, 2, 3, 4, 5, 6, 7), 3);

        assertThat(result).hasSize(3);
        assertThat(result.get(0)).containsExactly(1, 2, 3);
        assertThat(result.get(1)).containsExactly(4, 5);
        assertThat(result.get(2)).containsExactly(6, 7);
    }

    @Test
    void moreThreadsThanUrls_oneUrlPerPartition() {
        // 2 URL на 5 потоков => только 2 подсписка
        var result = ListPartitioner.partition(List.of("a", "b"), 5);

        assertThat(result).hasSize(2);
        assertThat(result.get(0)).containsExactly("a");
        assertThat(result.get(1)).containsExactly("b");
    }

    @Test
    void singleThread_returnsOnePartition() {
        var result = ListPartitioner.partition(List.of(1, 2, 3), 1);

        assertThat(result).hasSize(1);
        assertThat(result.getFirst()).containsExactly(1, 2, 3);
    }

    @Test
    void emptyList_returnsEmpty() {
        assertThat(ListPartitioner.partition(List.of(), 4)).isEmpty();
    }

    @Test
    void allElementsPreserved() {
        var input = List.of(10, 20, 30, 40, 50);
        var result = ListPartitioner.partition(input, 3);

        // Все элементы должны присутствовать ровно по одному разу
        var flat = result.stream().flatMap(List::stream).toList();
        assertThat(flat).containsExactlyElementsOf(input);
    }
}
