(ns rogue.demo.state.routes
  "Route definitions and handlers"
  (:require [rogue.demo.state.navigation :as nav]
            [rogue.demo.ui.content :as content]
            [ty.router :as router]))

;; ============================================================================
;; Route Definitions
;; ============================================================================

(def routes
  "Route configuration - vector of route maps"
  [;; Root / welcome
   {:id ::root
    :segment ""
    :view content/welcome-page}

   ;; Datasets module
   {:id ::nav/datasets
    :segment "datasets"
    :view content/datasets-landing}
   {:id ::nav/datasets-modeling
    :segment "datasets/modeling"
    :view content/datasets-modeling}
   {:id ::nav/datasets-graphql
    :segment "datasets/graphql"
    :view content/datasets-graphql}

   ;; Robotics module
   {:id ::nav/robotics
    :segment "robotics"
    :view content/robotics-landing}
   {:id ::nav/robotics-locations
    :segment "robotics/locations"
    :view content/robotics-locations}
   {:id ::nav/robotics-git
    :segment "robotics/git"
    :view content/robotics-git}
   {:id ::nav/robotics-pools
    :segment "robotics/pools"
    :view content/robotics-pools}
   {:id ::nav/robotics-robots
    :segment "robotics/robots"
    :view content/robotics-robots}
   {:id ::nav/robotics-reports
    :segment "robotics/reports"
    :view content/robotics-reports}

   ;; IAM module
   {:id ::nav/iam
    :segment "iam"
    :view content/iam-landing}
   {:id ::nav/iam-users
    :segment "iam/users"
    :view content/iam-users}
   {:id ::nav/iam-groups
    :segment "iam/groups"
    :view content/iam-groups}
   {:id ::nav/iam-roles
    :segment "iam/roles"
    :view content/iam-roles}
   {:id ::nav/iam-apps
    :segment "iam/apps"
    :view content/iam-apps}
   {:id ::nav/iam-apis
    :segment "iam/apis"
    :view content/iam-apis}])

;; Register routes with ty.router by linking to root
(router/link ::router/root routes)

;; ============================================================================
;; Route Helpers
;; ============================================================================

(defn current-route
  "Get current active route by checking which one is rendered"
  []
  (some #(when (router/rendered? (:id %) true) (:id %)) routes))

(defn get-view
  "Get view function for current route"
  []
  (when-let [route (some #(when (router/rendered? (:id %) true) %) routes)]
    (:view route)))
