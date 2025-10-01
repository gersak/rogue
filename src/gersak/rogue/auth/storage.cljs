(ns gersak.rogue.auth.storage
  "localStorage operations for managing EYWA backend connections"
  (:require [clojure.edn :as edn]))

;; ============================================================================
;; Constants
;; ============================================================================

(def ^:private storage-key "eywa.connections")

;; ============================================================================
;; Core Storage Operations
;; ============================================================================

(defn load-connections
  "Load connections from localStorage, returns vector of connection maps"
  []
  (when-let [stored (.getItem js/localStorage storage-key)]
    (try
      (let [parsed (edn/read-string stored)]
        (if (sequential? parsed)
          (vec parsed)
          (do
            (js/console.warn "Invalid connections format, resetting")
            [])))
      (catch :default e
        (js/console.error "Failed to parse connections" e)
        []))))

(defn save-connections!
  "Save connections to localStorage"
  [connections]
  (try
    (.setItem js/localStorage storage-key (pr-str connections))
    true
    (catch :default e
      (js/console.error "Failed to save connections" e)
      false)))

;; ============================================================================
;; Connection Management
;; ============================================================================

(defn add-connection!
  "Add a new connection. Returns updated connection list."
  [name url]
  (let [id (str "ID:" (random-uuid))
        new-conn {:id id
                  :name name
                  :url url
                  :selected false}
        current (or (load-connections) [])
        updated (conj current new-conn)]
    (save-connections! updated)
    updated))

(defn remove-connection!
  "Remove a connection by id. Returns updated list."
  [id]
  (let [current (load-connections)
        updated (vec (remove #(= (:id %) id) current))]
    (save-connections! updated)
    updated))

(defn select-connection!
  "Mark a connection as selected (and unselect others). Returns updated list."
  [id]
  (let [current (load-connections)
        updated (mapv #(assoc % :selected (= (:id %) id)) current)]
    (save-connections! updated)
    updated))

(defn update-connection!
  "Update an existing connection. Returns updated list."
  [id updates]
  (let [current (load-connections)
        updated (mapv #(if (= (:id %) id)
                         (merge % updates)
                         %)
                      current)]
    (save-connections! updated)
    updated))

;; ============================================================================
;; Query Functions
;; ============================================================================

(defn get-selected-connection
  "Get the currently selected connection, or nil if none selected"
  []
  (some #(when (:selected %) %) (load-connections)))

(defn get-connection-by-id
  "Get a specific connection by id"
  [id]
  (some #(when (= (:id %) id) %) (load-connections)))

(defn has-connections?
  "Check if any connections exist"
  []
  (seq (load-connections)))

;; ============================================================================
;; Initialization
;; ============================================================================

(defn ensure-default-connection!
  "Create a default localhost connection if none exists"
  []
  (when-not (has-connections?)
    (add-connection! "Localhost" "http://localhost:8080")
    (select-connection! (-> (load-connections) first :id))))
