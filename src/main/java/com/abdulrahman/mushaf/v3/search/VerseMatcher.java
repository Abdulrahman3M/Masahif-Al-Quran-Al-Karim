package com.abdulrahman.mushaf.v3.search;

import java.util.ArrayList;
import java.util.List;

public final class VerseMatcher {
    private VerseMatcher() {}

    public static List<Integer> matches(String[] corpus, int source) {
        String[] left = corpus[source].split(" ");
        int[] scores = new int[corpus.length];
        List<Integer> hits = new ArrayList<>();
        for (int id = 0; id < corpus.length; id++) {
            if (id == source) continue;
            if (corpus[id].equals(corpus[source])) {
                scores[id] = left.length + 1;
            } else {
                String[] right = corpus[id].split(" ");
                int[] run = new int[right.length + 1];
                for (String word : left) {
                    for (int j = right.length; j > 0; j--) {
                        run[j] = word.equals(right[j-1]) ? run[j-1] + 1 : 0;
                        scores[id] = Math.max(scores[id], run[j]);
                    }
                }
            }
            if (scores[id] >= 2) hits.add(id);
        }
        hits.sort((a,b) -> Integer.compare(scores[b], scores[a]));
        return hits;
    }

    // Align original words so an insertion does not mark the entire suffix.
    public static boolean[][] shared(String[] a, String[] b) {
        int[][] lengths = new int[a.length+1][b.length+1];
        for (int i=a.length-1; i>=0; i--) {
            for (int j=b.length-1; j>=0; j--) {
                lengths[i][j] = a[i].equals(b[j]) ? 1 + lengths[i+1][j+1]
                        : Math.max(lengths[i+1][j], lengths[i][j+1]);
            }
        }
        boolean[][] keep = {new boolean[a.length], new boolean[b.length]};
        int i=0, j=0;
        while (i<a.length && j<b.length) {
            if (a[i].equals(b[j])) {
                keep[0][i++] = true;
                keep[1][j++] = true;
            } else if (lengths[i+1][j] >= lengths[i][j+1]) i++;
            else j++;
        }
        return keep;
    }
}