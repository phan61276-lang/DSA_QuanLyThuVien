package library.ds;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

public class AvlTree<K extends Comparable<K>, V> {
    private static final class Node<K, V> {
        K key;
        V value;
        Node<K, V> left;
        Node<K, V> right;
        int height = 1;
        int size = 1;

        Node(K key, V value) {
            this.key = key;
            this.value = value;
        }
    }

    private Node<K, V> root;
    private final Comparator<? super K> comparator;

    public AvlTree() {
        this(null);
    }

    public AvlTree(Comparator<? super K> comparator) {
        this.comparator = comparator;
    }

    private int compareKeys(K a, K b) {
        if (comparator != null) return comparator.compare(a, b);
        return a.compareTo(b);
    }

    public int size() { return size(root); }
    public boolean isEmpty() { return root == null; }
    public int height() { return height(root); }

    public V get(K key) {
        Objects.requireNonNull(key, "Key khong duoc null");
        Node<K, V> cur = root;
        while (cur != null) {
            int cmp = compareKeys(key, cur.key);
            if (cmp == 0) return cur.value;
            cur = cmp < 0 ? cur.left : cur.right;
        }
        return null;
    }

    public boolean contains(K key) { return get(key) != null; }

    public void put(K key, V value) {
        Objects.requireNonNull(key, "Key khong duoc null");
        root = insertNode(root, key, value);
    }

    @SuppressWarnings("unchecked")
    public V remove(K key) {
        Objects.requireNonNull(key, "Key khong duoc null");
        Object[] removed = new Object[1];
        root = deleteNode(root, key, removed);
        return (V) removed[0];
    }

    public K minKey() {
        return root == null ? null : minNode(root).key;
    }

    public K maxKey() {
        if (root == null) return null;
        Node<K, V> cur = root;
        while (cur.right != null) cur = cur.right;
        return cur.key;
    }

    public K floorKey(K key) {
        Objects.requireNonNull(key, "Key khong duoc null");
        Node<K, V> cur = root, ans = null;
        while (cur != null) {
            int cmp = compareKeys(key, cur.key);
            if (cmp == 0) return cur.key;
            if (cmp > 0) { ans = cur; cur = cur.right; }
            else cur = cur.left;
        }
        return ans == null ? null : ans.key;
    }

    public K ceilingKey(K key) {
        Objects.requireNonNull(key, "Key khong duoc null");
        Node<K, V> cur = root, ans = null;
        while (cur != null) {
            int cmp = compareKeys(key, cur.key);
            if (cmp == 0) return cur.key;
            if (cmp < 0) { ans = cur; cur = cur.left; }
            else cur = cur.right;
        }
        return ans == null ? null : ans.key;
    }

    /** 1-based kthKey: k = 1 la nho nhat */
    public K kthKey(int k) {
        if (k < 1 || k > size()) return null;
        Node<K, V> cur = root;
        while (cur != null) {
            int leftSize = size(cur.left);
            if (k <= leftSize) cur = cur.left;
            else if (k == leftSize + 1) return cur.key;
            else { k -= leftSize + 1; cur = cur.right; }
        }
        return null;
    }

    /** So khoa < key */
    public int rank(K key) {
        Objects.requireNonNull(key, "Key khong duoc null");
        int count = 0;
        Node<K, V> cur = root;
        while (cur != null) {
            int cmp = compareKeys(key, cur.key);
            if (cmp <= 0) cur = cur.left;
            else {
                count += size(cur.left) + 1;
                cur = cur.right;
            }
        }
        return count;
    }

    public List<V> inorderValues() {
        List<V> res = new ArrayList<>();
        inorder(root, res);
        return res;
    }

    public List<V> rangeValues(K low, K high) {
        Objects.requireNonNull(low, "low khong duoc null");
        Objects.requireNonNull(high, "high khong duoc null");
        List<V> res = new ArrayList<>();
        if (compareKeys(low, high) > 0) return res;
        range(root, low, high, res);
        return res;
    }

    public boolean isValidAvl() {
        return checkValid(root, null, null);
    }

    private int height(Node<K, V> n) { return n == null ? 0 : n.height; }
    private int size(Node<K, V> n) { return n == null ? 0 : n.size; }
    private int balanceFactor(Node<K, V> n) { return n == null ? 0 : height(n.left) - height(n.right); }

    private void updateMeta(Node<K, V> n) {
        n.height = 1 + Math.max(height(n.left), height(n.right));
        n.size = 1 + size(n.left) + size(n.right);
    }

    private Node<K, V> rotateRight(Node<K, V> y) {
        Node<K, V> x = y.left;
        y.left = x.right;
        x.right = y;
        updateMeta(y);
        updateMeta(x);
        return x;
    }

    private Node<K, V> rotateLeft(Node<K, V> x) {
        Node<K, V> y = x.right;
        x.right = y.left;
        y.left = x;
        updateMeta(x);
        updateMeta(y);
        return y;
    }

    private Node<K, V> rebalance(Node<K, V> n) {
        updateMeta(n);
        int bf = balanceFactor(n);
        if (bf > 1) {
            if (balanceFactor(n.left) < 0) n.left = rotateLeft(n.left); // LR
            return rotateRight(n); // LL
        }
        if (bf < -1) {
            if (balanceFactor(n.right) > 0) n.right = rotateRight(n.right); // RL
            return rotateLeft(n); // RR
        }
        return n;
    }

    private Node<K, V> insertNode(Node<K, V> n, K key, V value) {
        if (n == null) return new Node<>(key, value);
        int cmp = compareKeys(key, n.key);
        if (cmp < 0) n.left = insertNode(n.left, key, value);
        else if (cmp > 0) n.right = insertNode(n.right, key, value);
        else { n.value = value; return n; }
        return rebalance(n);
    }

    private Node<K, V> deleteNode(Node<K, V> n, K key, Object[] removed) {
        if (n == null) return null;
        int cmp = compareKeys(key, n.key);
        if (cmp < 0) n.left = deleteNode(n.left, key, removed);
        else if (cmp > 0) n.right = deleteNode(n.right, key, removed);
        else {
            if (removed[0] == null) removed[0] = n.value;
            if (n.left == null || n.right == null) {
                return (n.left != null) ? n.left : n.right;
            }
            Node<K, V> succ = minNode(n.right);
            n.key = succ.key;
            n.value = succ.value;
            n.right = deleteNode(n.right, succ.key, new Object[1]);
        }
        return rebalance(n);
    }

    private Node<K, V> minNode(Node<K, V> n) {
        while (n.left != null) n = n.left;
        return n;
    }

    private void inorder(Node<K, V> n, List<V> out) {
        if (n == null) return;
        inorder(n.left, out);
        out.add(n.value);
        inorder(n.right, out);
    }

    private void range(Node<K, V> n, K low, K high, List<V> out) {
        if (n == null) return;
        if (compareKeys(n.key, low) > 0) range(n.left, low, high, out);
        if (compareKeys(n.key, low) >= 0 && compareKeys(n.key, high) <= 0) out.add(n.value);
        if (compareKeys(n.key, high) < 0) range(n.right, low, high, out);
    }

    private boolean checkValid(Node<K, V> n, K lo, K hi) {
        if (n == null) return true;
        if (lo != null && compareKeys(n.key, lo) <= 0) return false;
        if (hi != null && compareKeys(n.key, hi) >= 0) return false;
        if (Math.abs(balanceFactor(n)) > 1) return false;
        if (n.height != 1 + Math.max(height(n.left), height(n.right))) return false;
        if (n.size != 1 + size(n.left) + size(n.right)) return false;
        return checkValid(n.left, lo, n.key) && checkValid(n.right, n.key, hi);
    }
}
