package org.recompile.freej2me;

import java.lang.ref.WeakReference;
import java.lang.reflect.*;
import java.util.*;
import org.recompile.mobile.Mobile;
import org.recompile.mobile.MobilePlatform;

final class ValueSearch {
    private static final int MAX_OBJECTS = 12000, MAX_VALUES = 250000, MAX_RESULTS = 4096;
    private final ArrayList<Slot> matches = new ArrayList<Slot>();
    private boolean searched, limited;
    private int inspected;
    boolean hasSearch() { return searched; }
    boolean isLimited() { return limited; }
    int size() { return matches.size(); }
    Slot get(int index) { return matches.get(index); }
    void reset() { matches.clear(); searched = false; limited = false; inspected = 0; }

    private static ClassLoader loader() {
        MobilePlatform platform = Mobile.getPlatform();
        return platform == null ? null : platform.loader;
    }
    private static ArrayList<Class<?>> classes(ClassLoader loader) {
        ArrayList<Class<?>> result = new ArrayList<Class<?>>();
        synchronized (Mobile.memClasses) {
            for (WeakReference<Class<?>> ref : Mobile.memClasses) {
                Class<?> type = ref.get();
                if (type != null && type.getClassLoader() == loader) result.add(type);
            }
        }
        // Stable order makes table generation deterministic.
        Collections.sort(result, new Comparator<Class<?>>() {
            public int compare(Class<?> a, Class<?> b) { return a.getName().compareTo(b.getName()); }
        });
        return result;
    }

    private static final class Node {
        final Object object; final String path;
        Node(Object object, String path) { this.object = object; this.path = path; }
    }

    void search(int wanted) {
        reset(); searched = true;
        ClassLoader loader = loader();
        if (loader == null) return;
        ArrayDeque<Node> queue = new ArrayDeque<Node>();
        IdentityHashMap<Object, Boolean> seen = new IdentityHashMap<Object, Boolean>();
        Object midlet = Mobile.midlet;
        enqueue(midlet, midlet == null ? null : join("M", midlet.getClass().getName()), loader, queue, seen);
        for (Class<?> type : classes(loader)) {
            collectFields(type, null, null, loader, wanted, queue, seen);
            if (atLimit()) return;
        }
        // The current screen may be temporary: keep it session-only unless reached through a stable root.
        boolean screenAdded = false;
        while (!queue.isEmpty() || !screenAdded) {
            if (queue.isEmpty()) {
                screenAdded = true;
                if (Mobile.getDisplay() != null) enqueue(Mobile.getDisplay().getCurrent(), null, loader, queue, seen);
                if (queue.isEmpty()) break;
            }
            Node node = queue.removeFirst();
            Object object = node.object;
            Class<?> type = object.getClass();
            if (type.isArray()) {
                Class<?> element = type.getComponentType();
                int length = Array.getLength(object);
                for (int i = 0; i < length; i++) {
                    if (atLimit()) return;
                    if (isNumber(element)) {
                        inspected++;
                        if (readNumber(Array.get(object, i)) == wanted)
                            matches.add(new Slot(object, null, i, element,
                                    append(node.path, "I", type.getName(), Integer.toString(length), Integer.toString(i))));
                    } else if (!element.isPrimitive()) {
                        enqueue(Array.get(object, i),
                                append(node.path, "I", type.getName(), Integer.toString(length), Integer.toString(i)),
                                loader, queue, seen);
                        if (seen.size() >= MAX_OBJECTS) break;
                    } else break;
                }
            } else if (type == Vector.class) {
                for (Object child : ((Vector<?>) object).toArray()) enqueue(child, null, loader, queue, seen);
            } else if (type == Hashtable.class) {
                Enumeration<?> values = ((Hashtable<?, ?>) object).elements();
                while (values.hasMoreElements() && seen.size() < MAX_OBJECTS)
                    enqueue(values.nextElement(), null, loader, queue, seen);
            } else {
                for (Class<?> owner = type; owner != null && owner.getClassLoader() == loader;
                     owner = owner.getSuperclass()) collectFields(owner, object, node.path, loader, wanted, queue, seen);
            }
            if (atLimit()) return;
        }
    }

    private void collectFields(Class<?> type, Object owner, String path, ClassLoader loader, int wanted,
            ArrayDeque<Node> queue, IdentityHashMap<Object, Boolean> seen) {
        try {
            for (Field field : type.getDeclaredFields()) {
                int flags = field.getModifiers();
                if (Modifier.isStatic(flags) != (owner == null)) continue;
                Class<?> kind = field.getType();
                if (kind.isPrimitive() && (!isNumber(kind) || Modifier.isFinal(flags))) continue;
                if (atLimit()) return;
                try {
                    field.setAccessible(true);
                    Object value = field.get(owner);
                    String fieldPath = owner == null
                            ? join("S", type.getName(), field.getName(), kind.getName())
                            : append(path, "F", owner.getClass().getName(), type.getName(), field.getName(), kind.getName());
                    if (isNumber(kind)) {
                        inspected++;
                        if (readNumber(value) == wanted) matches.add(new Slot(owner, field, -1, kind, fieldPath));
                    } else enqueue(value, fieldPath, loader, queue, seen);
                } catch (ReflectiveOperationException | RuntimeException ignored) { }
            }
        } catch (LinkageError ignored) { }
    }

    private void enqueue(Object object, String path, ClassLoader loader, ArrayDeque<Node> queue,
                         IdentityHashMap<Object, Boolean> seen) {
        if (object == null || seen.containsKey(object)) return;
        Class<?> type = object.getClass();
        if (!(type.getClassLoader() == loader || type.isArray() || type == Vector.class || type == Hashtable.class)) return;
        if (seen.size() >= MAX_OBJECTS) { limited = true; return; }
        seen.put(object, Boolean.TRUE);
        queue.addLast(new Node(object, path));
    }
    private boolean atLimit() {
        if (inspected >= MAX_VALUES || matches.size() >= MAX_RESULTS) { limited = true; return true; }
        return false;
    }
    void narrow(int wanted) {
        for (Iterator<Slot> it = matches.iterator(); it.hasNext();) {
            Long current = it.next().read();
            if (current == null || current.longValue() != wanted) it.remove();
        }
    }

    List<String> locators() {
        LinkedHashSet<String> paths = new LinkedHashSet<String>();
        for (Slot slot : matches) if (slot.path != null && slot.read() != null) paths.add(slot.path);
        return new ArrayList<String>(paths);
    }

    int restore(List<String> paths) {
        reset(); searched = true;
        ClassLoader loader = loader();
        if (loader == null) return 0;
        HashMap<String, Class<?>> loaded = new HashMap<String, Class<?>>();
        for (Class<?> type : classes(loader)) loaded.put(type.getName(), type);
        for (String path : new LinkedHashSet<String>(paths)) {
            Slot slot = resolve(path, loaded, loader);
            if (slot != null && slot.read() != null) matches.add(slot);
            if (matches.size() >= MAX_RESULTS) break;
        }
        return matches.size();
    }

    private static String join(String... parts) {
        StringBuilder b = new StringBuilder();
        for (String part : parts) {
            if (part.indexOf('\t') >= 0 || part.indexOf('\r') >= 0 || part.indexOf('\n') >= 0) return null;
            if (b.length() > 0) b.append('\t');
            b.append(part);
        }
        return b.toString();
    }
    private static String append(String parent, String... parts) {
        if (parent == null || parent.length() > 1700) return null;
        String segment = join(parts);
        if (segment == null || parent.length() + segment.length() + 1 > 1800) return null;
        return parent + "\t" + segment;
    }

    /** Resolve only loaded classes and exact types; never infer by a bare field name/value. */
    private static Slot resolve(String path, Map<String, Class<?>> loaded, ClassLoader loader) {
        if (path == null || path.length() > 8192) return null;
        String[] p = path.split("\t", -1);
        Object owner = null;
        try {
            int i = 0;
            if ("M".equals(p[i])) {
                owner = Mobile.midlet;
                if (owner == null || owner.getClass().getClassLoader() != loader || !owner.getClass().getName().equals(p[1])) return null;
                i = 2;
            } else if ("S".equals(p[i])) {
                Class<?> type = loaded.get(p[1]);
                if (type == null) return null;
                Field f = type.getDeclaredField(p[2]);
                if (!Modifier.isStatic(f.getModifiers()) || !f.getType().getName().equals(p[3])) return null;
                f.setAccessible(true);
                i = 4;
                if (i == p.length) return writable(f) ? new Slot(null, f, -1, f.getType(), path) : null;
                owner = f.get(null);
            } else return null;
            while (i < p.length && owner != null) {
                String step = p[i++];
                if ("F".equals(step)) {
                    if (!owner.getClass().getName().equals(p[i++])) return null;
                    Class<?> type = loaded.get(p[i++]);
                    if (type == null || !type.isInstance(owner)) return null;
                    Field f = type.getDeclaredField(p[i++]);
                    if (Modifier.isStatic(f.getModifiers()) || !f.getType().getName().equals(p[i++])) return null;
                    f.setAccessible(true);
                    if (i == p.length) return writable(f) ? new Slot(owner, f, -1, f.getType(), path) : null;
                    owner = f.get(owner);
                } else if ("I".equals(step)) {
                    Class<?> arr = owner.getClass();
                    if (!arr.isArray() || !arr.getName().equals(p[i++])) return null;
                    int length = Integer.parseInt(p[i++]), index = Integer.parseInt(p[i++]);
                    if (Array.getLength(owner) != length || index < 0 || index >= length) return null;
                    if (i == p.length) return isNumber(arr.getComponentType()) ? new Slot(owner, null, index, arr.getComponentType(), path) : null;
                    owner = Array.get(owner, index);
                } else return null;
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) { }
        return null;
    }
    private static boolean writable(Field f) { return isNumber(f.getType()) && !Modifier.isFinal(f.getModifiers()); }
    private static boolean isNumber(Class<?> kind) {
        return kind == byte.class || kind == short.class || kind == int.class || kind == long.class;
    }
    private static long readNumber(Object value) { return ((Number) value).longValue(); }

    static final class Slot {
        private final WeakReference<Object> owner;
        private final Field field;
        private final int index;
        private final Class<?> kind;
        final String path;
        private Slot(Object owner, Field field, int index, Class<?> kind, String path) {
            this.owner = owner == null ? null : new WeakReference<Object>(owner);
            this.field = field; this.index = index; this.kind = kind; this.path = path;
        }
        Long read() {
            Object object = owner == null ? null : owner.get();
            if (owner != null && object == null) return null;
            try { return Long.valueOf(readNumber(field == null ? Array.get(object, index) : field.get(object))); }
            catch (ReflectiveOperationException | RuntimeException | LinkageError error) { return null; }
        }
        boolean accepts(int value) {
            if (kind == byte.class) return value >= Byte.MIN_VALUE && value <= Byte.MAX_VALUE;
            if (kind == short.class) return value >= Short.MIN_VALUE && value <= Short.MAX_VALUE;
            return true;
        }
        boolean write(int value) {
            Object object = owner == null ? null : owner.get();
            if ((owner != null && object == null) || !accepts(value)) return false;
            // Re-check the structural path immediately before writing, to reject replaced objects.
            if (path != null) {
                ClassLoader loader = loader();
                if (loader == null) return false;
                HashMap<String, Class<?>> loaded = new HashMap<String, Class<?>>();
                for (Class<?> type : classes(loader)) loaded.put(type.getName(), type);
                Slot fresh = resolve(path, loaded, loader);
                if (fresh == null || (fresh.owner == null ? null : fresh.owner.get()) != object
                        || !Objects.equals(field, fresh.field) || fresh.index != index) return false;
            }
            Object boxed;
            if (kind == byte.class) boxed = Byte.valueOf((byte) value);
            else if (kind == short.class) boxed = Short.valueOf((short) value);
            else if (kind == long.class) boxed = Long.valueOf(value);
            else boxed = Integer.valueOf(value);
            try {
                if (field == null) Array.set(object, index, boxed); else field.set(object, boxed);
                return true;
            } catch (ReflectiveOperationException | RuntimeException | LinkageError error) { return false; }
        }
        String label() {
            if (field != null) return field.getDeclaringClass().getName() + "." + field.getName();
            return kind.getName() + "[" + index + "]";
        }
    }
}
