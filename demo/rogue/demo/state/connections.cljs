(ns rogue.demo.state.connections
  "Backend connections state management."
  (:require [rogue.demo.state :as state]))

;; ============================================================================
;; Read Methods
;; ============================================================================

(defmethod state/read ::list [_ _]
  (:connections @state/db))

;; ============================================================================
;; Write Methods
;; ============================================================================

(defmethod state/write ::set-all [_ {:keys [connections]}]
  (swap! state/db assoc :connections connections))

(defmethod state/write ::add [_ {:keys [connection]}]
  (swap! state/db update :connections conj connection))

(defmethod state/write ::remove [_ {:keys [id]}]
  (swap! state/db update :connections
         (fn [conns]
           (vec (remove #(= (:id %) id) conns)))))
