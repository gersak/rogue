(ns rogue.demo.ui.icons
  "Icon registration for Ty components"
  (:require
   [ty.lucide :as lucide]))

;; ============================================================================
;; Icon Registration
;; ============================================================================

(js/window.tyIcons.register
 #js {;; Navigation
      "home" lucide/home
      "user" lucide/user
      "settings" lucide/settings
      "menu" lucide/menu
      "x" lucide/x

               ;; Actions
      "login" lucide/log-in
      "logout" lucide/log-out
      "save" lucide/save
      "edit" lucide/edit-2
      "trash" lucide/trash-2
      "plus" lucide/plus
      "check" lucide/check
      "lock" lucide/lock

               ;; UI
      "chevron-down" lucide/chevron-down
      "chevron-up" lucide/chevron-up
      "chevron-left" lucide/chevron-left
      "chevron-right" lucide/chevron-right
      "list" lucide/list

               ;; Status
      "alert-circle" lucide/alert-circle
      "info" lucide/info
      "check-circle" lucide/check-circle
      "x-circle" lucide/x-circle
      "circle" lucide/circle
      "loader" lucide/loader

       ;; Security & Users (for settings modal)
      "shield" lucide/shield
      "shield-off" lucide/shield-off
      "award" lucide/award
      "users" lucide/users
      "user-x" lucide/user-x
      "alert-triangle" lucide/alert-triangle})
