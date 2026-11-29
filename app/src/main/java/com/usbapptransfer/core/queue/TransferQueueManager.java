package com.usbapptransfer.core.queue;

import com.usbapptransfer.core.engine.TransferItemDescriptor;
import com.usbapptransfer.core.files.DuplicateDetector;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;

public final class TransferQueueManager {

    private static final TransferQueueManager INSTANCE = new TransferQueueManager();
    private final List<TransferQueueItem> queue = new ArrayList<>();

    private TransferQueueManager() {}

    public static TransferQueueManager getInstance() {
        return INSTANCE;
    }

    public synchronized int addAllAvoidExactDuplicates(List<TransferQueueItem> candidates) {
        Set<String> existingKeys = new HashSet<>();
        Set<String> existingSigs = new HashSet<>();
        for (TransferQueueItem item : queue) {
            existingKeys.add(item.getKey());
            existingSigs.add(DuplicateDetector.signature(item.getFileName(), item.getSizeBytes()));
        }
        int added = 0;
        for (TransferQueueItem candidate : candidates) {
            if (existingKeys.contains(candidate.getKey())) continue;
            boolean sigDup = existingSigs.contains(DuplicateDetector.signature(candidate.getFileName(), candidate.getSizeBytes()));
            queue.add(new TransferQueueItem(
                    candidate.getKey(),
                    candidate.getItemType(),
                    candidate.getFileName(),
                    candidate.getGroupId(),
                    candidate.getSizeBytes(),
                    candidate.isDuplicateWarning() || sigDup,
                    candidate.toDescriptor()::openStream));
            existingKeys.add(candidate.getKey());
            existingSigs.add(DuplicateDetector.signature(candidate.getFileName(), candidate.getSizeBytes()));
            added++;
        }
        return added;
    }

    public synchronized void removeByKey(String key) {
        Iterator<TransferQueueItem> it = queue.iterator();
        while (it.hasNext()) {
            if (it.next().getKey().equals(key)) {
                it.remove();
                break;
            }
        }
    }

    public synchronized void clear() {
        queue.clear();
    }

    public synchronized List<TransferQueueItem> getItemsSnapshot() {
        return Collections.unmodifiableList(new ArrayList<>(queue));
    }

    public synchronized List<TransferItemDescriptor> toDescriptors() {
        List<TransferItemDescriptor> out = new ArrayList<>(queue.size());
        for (TransferQueueItem item : queue) out.add(item.toDescriptor());
        return out;
    }

    public synchronized long getTotalBytes() {
        long sum = 0L;
        for (TransferQueueItem item : queue) sum += item.getSizeBytes();
        return sum;
    }

    public synchronized int size() {
        return queue.size();
    }
}
