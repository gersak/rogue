(ns rogue.demo.ui.avatar
  "Avatar generation utilities using DiceBear"
  (:require ["@dicebear/collection" :refer [glass]]
            ["@dicebear/core" :as dicebear]))

;; ============================================================================
;; Color Palette
;; ============================================================================

(def avatar-colors
  "Swedish-inspired soft pastels with character.
   Cool-toned palette - blues, greens, pinks, and purples."
  ["a8c5e0" ;; Swedish blue
   "daa5ba" ;; Rose hip
   "b8d4a8" ;; Forest sage
   "b8c8e0" ;; Periwinkle
   "c0d8d8" ;; Misty teal
   "9cc5d9" ;; Lake blue
   "e0b8b8" ;; Soft coral
   "a8d4c0" ;; Nordic mint
   "d0b8e0" ;; Soft violet
   "c8b8d8" ;; Lilac gray
   "a8d4c8" ;; Coastal
   "b8d8c8" ;; Sea glass
   "c8d8b0" ;; Lichen
   "d0b8d8" ;; Heather
   "b0d4d8" ;; Ice water
   "c8d0e0"]) ;; Slate blue

(defn string-hash
  "Simple string hash function for consistent color selection"
  [s]
  (reduce (fn [acc char]
            (-> acc
                (* 31)
                (+ (.charCodeAt char 0))
                (bit-and 0x7FFFFFFF)))
          0
          s))

(defn select-color
  "Select a color from the palette based on name hash"
  [name]
  (let [hash (string-hash (or name ""))
        index (mod hash (count avatar-colors))]
    (nth avatar-colors index)))

(defn avatar-url
  "Generate avatar data URI from name using DiceBear glass style.

   Options:
   - size: Avatar size in pixels (default: 48)"
  ([name]
   (avatar-url name {}))
  ([name {:keys [size]
          :or {size 48}}]
   (let [selected-color (select-color name)
         options (clj->js {:seed name
                           :size size
                           :backgroundColor avatar-colors})]
     (let [avatar (dicebear/createAvatar glass options)]
       (.toDataUri avatar)))))

(defn avatar-img
  "Render an avatar image component using glass style.

   Props:
   - name: User name to generate avatar from
   - size: CSS size (e.g., \"w-12 h-12\")
   - class: Additional CSS classes
   - alt: Alt text (defaults to name)"
  [{:keys [name size class alt]
    :or {size "w-12 h-12"
         class ""
         alt name}}]
  [:img
   {:src (avatar-url name {})
    :alt alt
    :class (str size " rounded-full border-2 ty-border- " class)}])
