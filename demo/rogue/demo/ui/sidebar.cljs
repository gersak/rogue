(ns rogue.demo.ui.sidebar
  "Sidebar navigation component with accordion modules"
  (:require [rogue.demo.state :as state]
            [ty.router :as router]))

;; ============================================================================
;; Event Handlers
;; ============================================================================

(defn on-module-click
  "Handle module header click - toggle expansion"
  [module-id]
  (state/write :rogue.demo.state.navigation/toggle-module {:module-id module-id}))

(defn on-section-click
  "Handle section click - navigate to route"
  [route]
  (state/write :rogue.demo.state.navigation/active-route {:route route})
  (router/navigate! route)
  (state/write :rogue.demo.state.navigation/close-sidebar {}))

(defn on-sidebar-overlay-click
  "Handle clicking outside sidebar on mobile - close it"
  []
  (state/write :rogue.demo.state.navigation/close-sidebar {}))

;; ============================================================================
;; Components
;; ============================================================================

(defn sidebar-header
  "Sidebar header - just top padding"
  []
  [:div.pt-2])

(defn section-item
  "Individual section item in module"
  [{:keys [id label route]} active-route]
  (let [is-active? (= route active-route)]
    [:button.w-full.text-left.px-4.py-2.5.rounded-lg.cursor-pointer.transition-all.duration-200.my-0.5
     {:key (str id)
      :class (if is-active?
               "ty-bg-primary-.ty-text-primary++.font-semibold.shadow-sm"
               "ty-text.hover:ty-bg-neutral--.hover:translate-x-1")
      :on {:click #(on-section-click route)}}
     [:div.flex.items-center.gap-2.pl-4
      (when is-active?
        [:div.w-1.h-1.rounded-full.ty-bg-primary])
      [:span.text-sm label]]]))

(defn module-item
  "Module with accordion functionality"
  [{:keys [id label route sections]} expanded-modules active-route]
  (let [;; Check if any route in this module is currently rendered
        has-active-route? (or (router/rendered? route)
                              (some #(router/rendered? (:route %)) sections))
        ;; Module is expanded if manually toggled OR has active route
        is-expanded? (or (contains? expanded-modules id)
                         has-active-route?)
        section-count (count sections)]
    [:div.mb-2
     {:key (str id)}

     ;; Module header (clickable)
     [:button.w-full.px-4.py-3.rounded-lg.cursor-pointer.flex.items-center.justify-between.transition-all.duration-200
      {:class (if is-expanded?
                "ty-bg-primary-.ty-text-primary++.shadow-sm"
                "ty-text+.hover:ty-bg-neutral--")
       :on {:click #(on-module-click id)}}
      [:span.font-semibold.text-sm.tracking-wide label]
      [:ty-icon {:name (if is-expanded? "chevron-down" "chevron-right")
                 :size "sm"
                 :class (str "transition-transform.duration-200 "
                             (if is-expanded? "rotate-0" ""))}]]

     ;; Module sections (animated height)
     [:div.overflow-hidden.transition-all.duration-300.ease-in-out
      {:style {:max-height (if is-expanded?
                             (str (* section-count 45) "px")
                             "0px")
               :opacity (if is-expanded? "1" "0")}}
      [:div.px-2.py-2.space-y-0.5
       (for [section sections]
         (section-item section active-route))]]]))

(defn sidebar-navigation
  "Navigation list with modules"
  []
  (let [config (state/read :rogue.demo.state.navigation/config)
        expanded-modules (state/read :rogue.demo.state.navigation/expanded-modules)
        active-route (state/read :rogue.demo.state.navigation/active-route)]
    [:nav.flex-1.overflow-y-auto.px-3.py-4
     (for [module config]
       (module-item module expanded-modules active-route))]))

(defn sidebar-content
  "Sidebar content structure"
  []
  [:div.flex.flex-col.h-full.ty-canvas
   (sidebar-header)
   (sidebar-navigation)])

;; ============================================================================
;; Main Component
;; ============================================================================

(defn sidebar
  "Main sidebar component with responsive behavior"
  []
  (let [is-open? (state/read :rogue.demo.state.navigation/sidebar-open?)]
    (list
     ;; Mobile overlay and sidebar (fixed position on mobile)
     (when is-open?
       (list
        ;; Overlay
        [:div.fixed.inset-0.bg-black.bg-opacity-50.z-40.lg:hidden
         {:on {:click on-sidebar-overlay-click}}]
        ;; Mobile sidebar (slides in from left)
        [:aside.fixed.top-0.left-0.h-full.w-64.z-50.ty-elevated.border-r.shadow-lg
         {:class "lg:hidden"}
         (sidebar-content)]))

     ;; Desktop sidebar (static in layout)
     [:aside.w-64.ty-content.border-r.overflow-hidden.h-full.hidden.lg:flex.lg:flex-col
      (sidebar-content)])))
