(ns gersak.rogue.utils.replicant
  "Helper utilities for Replicant rendering patterns"
  (:require [replicant.dom :as r]))

;; ============================================================================
;; Rendering Helpers
;; ============================================================================

(defn mount!
  "Mount a Replicant component to a DOM element"
  [element component]
  (r/render element component))

(defn unmount!
  "Unmount (clear) a Replicant component"
  [element]
  (set! (.-innerHTML element) ""))

;; ============================================================================
;; State Watching Pattern
;; ============================================================================

(defn watch-and-render!
  "Watch an atom and trigger re-render when it changes.
   
   Usage:
   (watch-and-render! state/auth-state ::auth-watch
                      (fn [] (mount! root-el (render-app))))"
  [atom-ref watch-key render-fn]
  (add-watch atom-ref watch-key
             (fn [_ _ old-val new-val]
               (when (not= old-val new-val)
                 (render-fn)))))

(defn unwatch!
  "Remove a watch from an atom"
  [atom-ref watch-key]
  (remove-watch atom-ref watch-key))

;; ============================================================================
;; Conditional Rendering Helpers
;; ============================================================================

(defn when-render
  "Render component only if condition is truthy"
  [condition component]
  (when condition component))

(defn cond-render
  "Render one of multiple components based on conditions.
   Similar to cond but for rendering.
   
   Usage:
   (cond-render
     loading? [loading-spinner]
     error? [error-message error]
     :else [main-content])"
  [& clauses]
  (loop [remaining clauses]
    (when (seq remaining)
      (let [condition (first remaining)
            component (second remaining)]
        (if (= condition :else)
          component
          (if condition
            component
            (recur (drop 2 remaining))))))))

;; ============================================================================
;; Event Handler Helpers
;; ============================================================================

(defn prevent-default
  "Wrap handler to prevent default event behavior"
  [handler]
  (fn [event]
    (.preventDefault event)
    (handler event)))

(defn stop-propagation
  "Wrap handler to stop event propagation"
  [handler]
  (fn [event]
    (.stopPropagation event)
    (handler event)))

(defn handle-ty-input
  "Extract value from Ty component event"
  [event]
  (.. event -detail -value))

(defn handle-ty-dropdown
  "Extract value and label from Ty dropdown event"
  [event]
  {:value (.. event -detail -value)
   :label (.. event -detail -label)})

(defn handle-ty-calendar
  "Extract date from Ty calendar event"
  [^js event]
  (.. event -detail -date))
