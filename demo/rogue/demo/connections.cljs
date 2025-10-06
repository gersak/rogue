(ns rogue.demo.connections
  "Backend connections state management."
  (:require [rogue.demo.app :as app]))

;; ============================================================================
;; Read Methods
;; ============================================================================

(defmethod app/read ::list [_ _]
  (:connections @app/state))

;; ============================================================================
;; Write Methods
;; ============================================================================

(defmethod app/write ::set-all [_ {:keys [connections]}]
  (swap! app/state assoc :connections connections))

(defmethod app/write ::add [_ {:keys [connection]}]
  (swap! app/state update :connections conj connection))

(defmethod app/write ::remove [_ {:keys [id]}]
  (swap! app/state update :connections
         (fn [conns]
           (vec (remove #(= (:id %) id) conns)))))

;; ============================================================================
;; Convenience Functions
;; ============================================================================

(defn get-connections []
  (app/read ::list {}))

(defn set-connections! [connections]
  (app/write ::set-all {:connections connections}))

(defn add-connection! [connection]
  (app/write ::add {:connection connection}))

(defn remove-connection! [id]
  (app/write ::remove {:id id}))
