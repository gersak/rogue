(ns rogue.demo.ui.app
  "Main authenticated application shell"
  (:require [rogue.demo.state :as state]
            [rogue.demo.state.auth :as auth]
            [rogue.demo.state.routes :as routes]
            [rogue.demo.ui.content :as content]
            [rogue.demo.ui.sidebar :as sidebar]
            [rogue.demo.ui.user-settings :as settings]))

;; ============================================================================
;; Event Handlers
;; ============================================================================

(defn on-logout-click
  "Handle logout button click"
  []
  (auth/signout!))

(defn on-settings-click
  "Open settings modal"
  []
  (settings/on-open-settings))

(defn on-hamburger-click
  "Handle hamburger menu click - toggle sidebar on mobile"
  []
  (state/write :rogue.demo.state.navigation/toggle-sidebar {}))

;; ============================================================================
;; Components
;; ============================================================================

(defn header
  "Application header with user info and logout"
  []
  (let [user (state/read :rogue.demo.state.auth/user)
        user-name (or (:name user) (:sub user) (:email user) "User")]
    [:header.ty-elevated.p-4.flex.items-center.justify-between.border-b.ty-border-
     [:div.flex.items-center.gap-4
      ;; Hamburger menu button (mobile only)
      [:button.md:hidden.ty-text.hover:ty-text-primary
       {:on {:click on-hamburger-click}}
       [:ty-icon {:name "menu"
                  :size "md"}]]

      [:h1.ty-text++.text-xl.font-bold "EYWA Application"]
      [:span.ty-text-.text-sm.hidden.sm:inline "Connected to EYWA"]]

     [:div.flex.items-center.gap-3
      [:div.text-right.hidden.sm:block
       [:div.ty-text.font-medium user-name]
       [:div.ty-text-.text-xs "Authenticated"]]

      ;; Settings button
      [:ty-button
       {:flavor "neutral"
        :size "sm"
        :on {:click on-settings-click}}
       [:ty-icon {:name "settings"
                  :size "sm"}]]

      ;; Logout button
      [:ty-button
       {:flavor "neutral"
        :size "sm"
        :on {:click on-logout-click}}
       [:ty-icon {:name "logout"
                  :size "sm"}]
       [:span.ml-2.hidden.sm:inline "Logout"]]]]))

(defn route-content
  "Render content based on current route using router's view function"
  []
  (if-let [view (routes/get-view)]
    (view)
    (content/welcome-page)))

(defn footer
  "Application footer"
  []
  [:footer.ty-elevated.p-4.border-t.ty-border-.text-center
   [:p.ty-text-.text-sm
    "EYWA Application • "
    [:a.ty-text-primary.underline
     {:href "https://github.com/gersak/rogue"
      :target "_blank"}
     "Documentation"]]])

(defn main-app
  []
  [:div.ty-canvas.w-full.h-screen.flex.flex-col
   (header)

   ;; Main container - centered with max-width, FULL HEIGHT
   [:div.flex-1.flex.justify-center.py-6.overflow-hidden
    [:div.flex.gap-4.w-full.max-w-7xl.mx-auto.px-4.h-full
     ;; Sidebar - hidden on small screens, visible on large
     [:div.hidden.lg:block.flex-shrink-0.h-full
      (sidebar/sidebar)]

     ;; Central content area - limited width, FULL HEIGHT
     [:main.flex-1.flex.flex-col.ty-content.overflow-hidden.max-w-4xl.h-full
      [:div.flex-1.overflow-auto
       (route-content)]
      (footer)]]]

   ;; Settings modal
   (settings/settings-modal)])
