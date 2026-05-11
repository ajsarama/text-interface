(ns text-interface.core
  (:require [clojure.data.json :as json])
  (:require [clojure.string :refer [split-lines join]]))

(import '[java.io StringReader StringWriter])

(defn- match-non-nil-id-to-id [id register-id]
  (let [bang (first id)
        number (parse-long (subs id 1))]
    (register-id number)
    (if (= bang "?")
      [:header/unknown-id number]
      [:header/id number])))

(defn- match-id-to-id [id next-id register-id]
  (if (nil? id)
    [:header/unknown-id next-id]
    (match-non-nil-id-to-id id register-id)))

(defn- match-to-header [match next-id register-id]
  (let [hashes (get match 1)
        title (get match 2)
        id (match-id-to-id (get match 3) next-id register-id)]
    (conj {:header/level (count hashes)
           :header/title title
           :header/body ""} id)))

(defn- recursive-map-children [f header]
  (let [header (f header)]
    (assoc
     header
     :header/children
     (into [] (map #(recursive-map-children f %) (:header/children header))))))

(defn- parse-tree [s]
  (let [used-indices (atom  #{})
        shared-index (atom 1)
        next-id (fn []
                  (loop [next @shared-index]
                    (if (contains? @used-indices next)
                      (recur (+ next 1))
                      (do
                        (reset! shared-index (+ 1 next))
                        next))))
        register-id (fn [id]
                      (reset! used-indices (conj @used-indices id)))
        lines (split-lines s)]
    (into
     []
     (map
      (fn [line]
        (let [matches (re-matches #"^(#{1,6}) (.+?)(?: ([!?]\d+))?$" line)]
          (if matches
            (match-to-header matches next-id register-id)
            line)))
      lines))))

(defn- recursive-collapse-tree [headers]
  (let [headers (drop-while string? headers)]
    (if
     (empty? headers)
      '()
      (let [head (first headers)
            tail (rest headers)
            head-level (:header/level head)
            [all-children remaining] (split-with #(or (string? %) (> (:header/level %) head-level)) tail)
            [string-children children] (split-with string? all-children)
            curr (-> head
                     (assoc :header/children (recursive-collapse-tree children))
                     (assoc :header/body (join "\n" string-children)))]
        (cons curr (recursive-collapse-tree remaining))))))

(defn- collapse-tree [headers]
  (let [headers (recursive-collapse-tree headers)]
    (into
     []
     (map
      (fn [h]
        (recursive-map-children
         #(cond-> %
            true (update :header/children (fn [c] (into [] c)))
            (contains? % :header/unknown-id) (update :header/unknown-id (fn [f] (f))))
         h))
      headers))))

(defn- parse-json-body [header]
  (let [body (:header/body header)
        matches (re-matches #"(?s)^```json\n(.+)\n```.*$" body)]
    (if matches
      (let [json-body (get matches 1)
            parsed (json/read (StringReader. json-body))]
        (assoc header :header/json parsed))
      header)))

(defn- parse-json-bodies [headers]
  (into
   []
   (map #(recursive-map-children parse-json-body %) headers)))

(defn parse-document [text]
  (parse-json-bodies (collapse-tree (parse-tree text))))

(defn dump-ast-to-file [trees writer]
  (run!
   (fn [h]
     (dotimes [_ (:header/level h)]
       (.write writer "#"))
     (.write writer " ")
     (.write writer (:header/title h))
     (.write writer "\n")
     (.write writer (:header/body h))
     (dump-ast-to-file (:header/children h) writer))
   trees))
