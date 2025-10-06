(ns rogue.demo.ui
  "UI state management (theme, modals, etc.)."
  (:require [rogue.demo.app :as app]))

;; ============================================================================
;; Read Methods
;; ============================================================================

(defmethod app/read ::show-add-form? [_ _]
  (get-in @app/state [:ui :show-add-connection]))

(defmethod app/read ::theme [_ _]
  (get-in @app/state [:ui :theme]))

;; ============================================================================
;; Write Methods
;; ============================================================================

(defmethod app/write ::toggle-add-form [_ _]
  (swap! app/state update-in [:ui :show-add-connection] not))

(defmethod app/write ::set-add-form-visible [_ {:keys [visible?]}]
  (swap! app/state assoc-in [:ui :show-add-connection] visible?))

(defmethod app/write ::set-theme [_ {:keys [theme]}]
  (swap! app/state assoc-in [:ui :theme] theme))

;; ============================================================================
;; Convenience Functions
;; ============================================================================

(defn show-add-form? []
  (app/read ::show-add-form? {}))

(defn toggle-add-form! []
  (app/write ::toggle-add-form {}))

(defn set-add-form-visible! [visible?]
  (app/write ::set-add-form-visible {:visible? visible?}))

(defn get-theme []
  (app/read ::theme {}))

(defn set-theme! [theme]
  (app/write ::set-theme {:theme theme}))
