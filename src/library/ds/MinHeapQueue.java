package library.ds;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

public class MinHeapQueue<T> {
    private Object[] data;
    private int size;
    private final Comparator<? super T> comparator;

    public MinHeapQueue() { this(16, null); }

    public MinHeapQueue(int initialCapacity) { this(initialCapacity, null); }

    public MinHeapQueue(Comparator<? super T> comparator) { this(16, comparator); }

    public MinHeapQueue(int initialCapacity, Comparator<? super T> comparator) {
        this.data = new Object[Math.max(4, initialCapacity)];
        this.size = 0;
        this.comparator = comparator;
    }

    public int size() { return size; }
    public boolean isEmpty() { return size == 0; }

    public void offer(T item) {
        Objects.requireNonNull(item, "Phan tu heap khong duoc null");
        if (size == data.length) grow();
        data[size] = item;
        siftUp(size++);
    }

    @SuppressWarnings("unchecked")
    public T peek() {
        return size == 0 ? null : (T) data[0];
    }

    @SuppressWarnings("unchecked")
    public T poll() {
        if (size == 0) return null;
        T top = (T) data[0];
        size--;
        data[0] = data[size];
        data[size] = null;
        if (size > 0) siftDown(0);
        return top;
    }

    public List<T> drainSorted() {
        List<T> out = new ArrayList<>(size);
        while (!isEmpty()) out.add(poll());
        return out;
    }

    @SuppressWarnings("unchecked")
    private int compareItems(T a, T b) {
        if (comparator != null) return comparator.compare(a, b);
        return ((Comparable<? super T>) a).compareTo(b);
    }

    @SuppressWarnings("unchecked")
    private void siftUp(int idx) {
        while (idx > 0) {
            int p = (idx - 1) / 2;
            if (compareItems((T) data[p], (T) data[idx]) <= 0) break;
            swap(idx, p);
            idx = p;
        }
    }

    @SuppressWarnings("unchecked")
    private void siftDown(int idx) {
        while (true) {
            int l = 2 * idx + 1, r = 2 * idx + 2, best = idx;
            if (l < size && compareItems((T) data[l], (T) data[best]) < 0) best = l;
            if (r < size && compareItems((T) data[r], (T) data[best]) < 0) best = r;
            if (best == idx) break;
            swap(idx, best);
            idx = best;
        }
    }

    private void grow() {
        data = Arrays.copyOf(data, data.length * 2);
    }

    private void swap(int i, int j) {
        Object tmp = data[i];
        data[i] = data[j];
        data[j] = tmp;
    }
}
