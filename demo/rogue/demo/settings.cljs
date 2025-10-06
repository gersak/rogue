(ns rogue.demo.settings
  "Settings modal state management."
  (:require [rogue.demo.app :as app]))

;; ============================================================================
;; Read Methods
;; ============================================================================

(defmethod app/read ::modal-open? [_ _]
  (get-in @app/state [:settings :show-modal]))

(defmethod app/read ::active-tab [_ _]
  (get-in @app/state [:settings :active-tab]))

(defmethod app/read ::form-data [_ _]
  (get-in @app/state [:settings :form-data]))

(defmethod app/read ::original-data [_ _]
  (get-in @app/state [:settings :original-data]))

(defmethod app/read ::errors [_ _]
  (get-in @app/state [:settings :errors]))

(defmethod app/read ::loading? [_ _]
  (get-in @app/state [:settings :loading]))

(defmethod app/read ::success [_ _]
  (get-in @app/state [:settings :success]))

;; ============================================================================
;; Write Methods
;; ============================================================================

(defmethod app/write ::show-modal [_ _]
  (swap! app/state assoc-in [:settings :show-modal] true))

(defmethod app/write ::hide-modal [_ _]
  (swap! app/state update :settings merge
         {:show-modal false
          :form-data {}
          :original-data {}
          :errors {}
          :success nil}))

(defmethod app/write ::set-tab [_ {:keys [tab]}]
  (swap! app/state assoc-in [:settings :active-tab] tab))

(defmethod app/write ::set-form-data [_ {:keys [data]}]
  (swap! app/state assoc-in [:settings :form-data] data))

(defmethod app/write ::set-original-data [_ {:keys [data]}]
  (swap! app/state assoc-in [:settings :original-data] data))

(defmethod app/write ::set-loading [_ {:keys [loading?]}]
  (swap! app/state assoc-in [:settings :loading] loading?))

(defmethod app/write ::set-errors [_ {:keys [errors]}]
  (swap! app/state assoc-in [:settings :errors] errors))

(defmethod app/write ::set-success [_ {:keys [message]}]
  (swap! app/state assoc-in [:settings :success] message))

;; ============================================================================
;; Convenience Functions
;; ============================================================================

(defn modal-open? []
  (app/read ::modal-open? {}))

(defn show-modal! []
  (app/write ::show-modal {}))

(defn hide-modal! []
  (app/write ::hide-modal {}))

(defn get-active-tab []
  (app/read ::active-tab {}))

(defn set-tab! [tab]
  (app/write ::set-tab {:tab tab}))

(defn get-form-data []
  (app/read ::form-data {}))

(defn set-form-data! [data]
  (app/write ::set-form-data {:data data}))

(defn set-original-data! [data]
  (app/write ::set-original-data {:data data}))

(defn get-errors []
  (app/read ::errors {}))

(defn set-errors! [errors]
  (app/write ::set-errors {:errors errors}))

(defn loading? []
  (app/read ::loading? {}))

(defn set-loading! [loading?]
  (app/write ::set-loading {:loading? loading?}))

(defn get-success []
  (app/read ::success {}))

(defn set-success! [message]
  (app/write ::set-success {:message message}))
