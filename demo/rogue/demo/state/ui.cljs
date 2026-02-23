(ns rogue.demo.state.ui
  "UI state management (theme, modals, etc.)."
  (:require [rogue.demo.state :as state]))

;; ============================================================================
;; Read Methods
;; ============================================================================

(defmethod state/read ::add-form-visible? [_ _]
  (get-in @state/db [:ui :show-add-connection]))

(defmethod state/read ::theme [_ _]
  (get-in @state/db [:ui :theme]))

;; ============================================================================
;; Write Methods
;; ============================================================================

(defmethod state/write ::toggle-add-form [_ _]
  (swap! state/db update-in [:ui :show-add-connection] not))

(defmethod state/write ::set-add-form-visible [_ {:keys [visible?]}]
  (swap! state/db assoc-in [:ui :show-add-connection] visible?))

(defmethod state/write ::set-theme [_ {:keys [theme]}]
  (swap! state/db assoc-in [:ui :theme] theme))
