package org.recompile.freej2me;

import java.lang.ref.WeakReference;
import java.lang.reflect.Array;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.Hashtable;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.Vector;

import org.recompile.mobile.Mobile;
import org.recompile.mobile.MobilePlatform;

final class ValueSearch {
    private static final int MAX_OBJECTS = 12000;
    private static final int MAX_VALUES = 250000;
    private static final int MAX_RESULTS = 4096;
    private final ArrayList<Slot> matches = new ArrayList<Slot>();
    private boolean searched;
    private int inspected;
    private boolean limited;

    boolean hasSearch() { return searched; }
    boolean isLimited() { return limited; }
    int size() { return matches.size(); }
    Slot get(int index) { return matches.get(index); }

    void reset() {
        matches.clear();
        searched = false;
        limited = false;
    }

    void search(int wanted) {
        reset();
        searched = true;
        inspected = 0;
        MobilePlatform platform = Mobile.getPlatform();
        ClassLoader loader = platform.loader;
        if (loader == null) { return; }

        ArrayList<Class<?>> classes = new ArrayList<Class<?>>();
        synchronized (Mobile.memClasses) {
            for (WeakReference<Class<?>> ref : Mobile.memClasses) {
                Class<?> type = ref.get();
                if (type != null && type.getClassLoader() == loader) { classes.add(type); }
            }
        }

        ArrayDeque<Object> queue = new ArrayDeque<Object>();
        IdentityHashMap<Object, Boolean> seen = new IdentityHashMap<Object, Boolean>();
        enqueue(Mobile.midlet, loader, queue, seen);
        if (Mobile.getDisplay() != null) {
            enqueue(Mobile.getDisplay().getCurrent(), loader, queue, seen);
        }
        for (Class<?> type : classes) {
            collectFields(type, null, loader, wanted, queue, seen);
            if (atLimit()) { return; }
        }

        while (!queue.isEmpty()) {
            Object object = queue.removeFirst();
            Class<?> type = object.getClass();
            if (type.isArray()) {
                Class<?> element = type.getComponentType();
                int length = Array.getLength(object);
                if (isNumber(element)) {
                    for (int i = 0; i < length; i++) {
                        if (atLimit()) { return; }
                        inspected++;
                        if (readNumber(Array.get(object, i)) == wanted) {
                            matches.add(new Slot(object, null, i, element));
                        }
                    }
                } else if (!element.isPrimitive()) {
                    for (Object child : (Object[]) object) {
                        enqueue(child, loader, queue, seen);
                        if (seen.size() == MAX_OBJECTS) { break; }
                    }
                }
            } else if (type == Vector.class) {
                for (Object child : ((Vector<?>) object).toArray()) {
                    enqueue(child, loader, queue, seen);
                }
            } else if (type == Hashtable.class) {
                Enumeration<?> values = ((Hashtable<?, ?>) object).elements();
                while (values.hasMoreElements()) {
                    enqueue(values.nextElement(), loader, queue, seen);
                    if (seen.size() == MAX_OBJECTS) { break; }
                }
            } else {
                for (Class<?> owner = type; owner != null && owner.getClassLoader() == loader;
                        owner = owner.getSuperclass()) {
                    collectFields(owner, object, loader, wanted, queue, seen);
                }
            }
            if (atLimit()) { return; }
        }
    }

    private void collectFields(Class<?> type, Object owner, ClassLoader loader, int wanted,
            ArrayDeque<Object> queue, IdentityHashMap<Object, Boolean> seen) {
        // An optional class may refer to a vendor API that is absent at runtime.
        try {
            for (Field field : type.getDeclaredFields()) {
                int flags = field.getModifiers();
                if (Modifier.isStatic(flags) != (owner == null)) { continue; }
                Class<?> kind = field.getType();
                if (kind.isPrimitive() && (!isNumber(kind) || Modifier.isFinal(flags))) {
                    continue;
                }
                if (atLimit()) { return; }
                try {
                    field.setAccessible(true);
                    Object value = field.get(owner);
                    if (isNumber(kind)) {
                        inspected++;
                        if (readNumber(value) == wanted) {
                            matches.add(new Slot(owner, field, -1, kind));
                        }
                    } else {
                        enqueue(value, loader, queue, seen);
                    }
                } catch (ReflectiveOperationException | RuntimeException ignored) {
                }
            }
        } catch (LinkageError ignored) {
        }
    }

    private void enqueue(Object object, ClassLoader loader, ArrayDeque<Object> queue,
            IdentityHashMap<Object, Boolean> seen) {
        if (object == null || seen.containsKey(object)) { return; }
        Class<?> type = object.getClass();
        if (!(type.getClassLoader() == loader || type.isArray()
                || type == Vector.class || type == Hashtable.class)) { return; }
        if (seen.size() >= MAX_OBJECTS) {
            limited = true;
            return;
        }
        seen.put(object, Boolean.TRUE);
        queue.addLast(object);
    }

    private boolean atLimit() {
        if (inspected >= MAX_VALUES || matches.size() >= MAX_RESULTS) {
            limited = true;
            return true;
        }
        return false;
    }

    void narrow(int wanted) {
        for (Iterator<Slot> it = matches.iterator(); it.hasNext();) {
            Long current = it.next().read();
            if (current == null || current.longValue() != wanted) { it.remove(); }
        }
    }

    private static boolean isNumber(Class<?> kind) {
        return kind == byte.class || kind == short.class || kind == int.class || kind == long.class;
    }

    private static long readNumber(Object value) { return ((Number) value).longValue(); }

    static final class Slot {
        private final WeakReference<Object> owner;
        private final Field field;
        private final int index;
        private final Class<?> kind;

        private Slot(Object owner, Field field, int index, Class<?> kind) {
            this.owner = owner == null ? null : new WeakReference<Object>(owner);
            this.field = field;
            this.index = index;
            this.kind = kind;
        }

        Long read() {
            Object object = owner == null ? null : owner.get();
            if (owner != null && object == null) { return null; }
            try {
                return Long.valueOf(readNumber(field == null ? Array.get(object, index) : field.get(object)));
            } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
                return null;
            }
        }

        boolean accepts(int value) {
            if (kind == byte.class) { return value >= Byte.MIN_VALUE && value <= Byte.MAX_VALUE; }
            if (kind == short.class) { return value >= Short.MIN_VALUE && value <= Short.MAX_VALUE; }
            return true;
        }

        boolean write(int value) {
            Object object = owner == null ? null : owner.get();
            if ((owner != null && object == null) || !accepts(value)) { return false; }
            Object boxed;
            if (kind == byte.class) { boxed = Byte.valueOf((byte) value); }
            else if (kind == short.class) { boxed = Short.valueOf((short) value); }
            else if (kind == long.class) { boxed = Long.valueOf(value); }
            else { boxed = Integer.valueOf(value); }
            try {
                if (field == null) { Array.set(object, index, boxed); }
                else { field.set(object, boxed); }
                return true;
            } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
                return false;
            }
        }

        String label() {
            if (field != null) { return field.getDeclaringClass().getName() + "." + field.getName(); }
            return kind.getName() + "[" + index + "]";
        }
    }
}
