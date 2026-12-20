-- uMe Database Migration: 00005_media_storage_and_integrity.sql
-- Adds media storage bucket & policies, prevents self friend requests,
-- enables friendship delete/participant read-cursor update, and auto-notifications.

-- 1. Remove any accidental self-friendships & enforce check constraint
DELETE FROM public.friendships WHERE requester_id = addressee_id;

DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint WHERE conname = 'no_self_friendship'
    ) THEN
        ALTER TABLE public.friendships
            ADD CONSTRAINT no_self_friendship CHECK (requester_id <> addressee_id);
    END IF;
END $$;

-- 2. Allow deleting friendships (decline request, cancel request, or unfriend)
DROP POLICY IF EXISTS "Users can delete friendships" ON public.friendships;
CREATE POLICY "Users can delete friendships"
ON public.friendships FOR DELETE
USING (auth.uid() = requester_id OR auth.uid() = addressee_id);

-- 3. Allow updating conversation participant read cursor (for accurate unread message badges)
DROP POLICY IF EXISTS "Users can update own participant record" ON public.conversation_participants;
CREATE POLICY "Users can update own participant record"
ON public.conversation_participants FOR UPDATE
USING (auth.uid() = user_id);

-- 4. Allow creating notifications (from triggers or authenticated clients)
DROP POLICY IF EXISTS "Users can insert notifications" ON public.notifications;
CREATE POLICY "Users can insert notifications"
ON public.notifications FOR INSERT
WITH CHECK (auth.uid() = actor_id OR actor_id IS NULL);

-- 5. Allow deleting own notifications
DROP POLICY IF EXISTS "Users can delete own notifications" ON public.notifications;
CREATE POLICY "Users can delete own notifications"
ON public.notifications FOR DELETE
USING (auth.uid() = user_id);

-- 6. Storage bucket for compressed avatars, post images, and chat images
INSERT INTO storage.buckets (id, name, public, file_size_limit, allowed_mime_types)
VALUES (
    'ume-media',
    'ume-media',
    true,
    5242880, -- 5 MB max safety cap (client compresses images far below this)
    ARRAY['image/jpeg', 'image/png', 'image/webp']
)
ON CONFLICT (id) DO UPDATE SET
    public = EXCLUDED.public,
    file_size_limit = EXCLUDED.file_size_limit,
    allowed_mime_types = EXCLUDED.allowed_mime_types;

-- Storage RLS Policies for ume-media bucket
DROP POLICY IF EXISTS "Public read access for uMe media" ON storage.objects;
CREATE POLICY "Public read access for uMe media"
ON storage.objects FOR SELECT
USING (bucket_id = 'ume-media');

DROP POLICY IF EXISTS "Authenticated users can upload uMe media" ON storage.objects;
CREATE POLICY "Authenticated users can upload uMe media"
ON storage.objects FOR INSERT
WITH CHECK (
    bucket_id = 'ume-media'
    AND auth.role() = 'authenticated'
    AND (storage.foldername(name))[2] = auth.uid()::text
);

DROP POLICY IF EXISTS "Users can update own uMe media" ON storage.objects;
CREATE POLICY "Users can update own uMe media"
ON storage.objects FOR UPDATE
USING (
    bucket_id = 'ume-media'
    AND auth.role() = 'authenticated'
    AND (storage.foldername(name))[2] = auth.uid()::text
);

DROP POLICY IF EXISTS "Users can delete own uMe media" ON storage.objects;
CREATE POLICY "Users can delete own uMe media"
ON storage.objects FOR DELETE
USING (
    bucket_id = 'ume-media'
    AND auth.role() = 'authenticated'
    AND (storage.foldername(name))[2] = auth.uid()::text
);

-- 7. Automatic Notifications Triggers (never notify self)

-- Notify on new friend request or accepted request
CREATE OR REPLACE FUNCTION public.handle_friendship_notification()
RETURNS TRIGGER AS $$
DECLARE
    actor_name TEXT;
BEGIN
    IF (TG_OP = 'INSERT' AND NEW.status = 'PENDING' AND NEW.requester_id <> NEW.addressee_id) THEN
        SELECT COALESCE(NULLIF(display_name, ''), username, 'Someone')
        INTO actor_name FROM public.profiles WHERE id = NEW.requester_id;

        INSERT INTO public.notifications (user_id, actor_id, type, title, message)
        VALUES (
            NEW.addressee_id,
            NEW.requester_id,
            'FRIEND_REQUEST',
            'New Friend Request',
            COALESCE(actor_name, 'Someone') || ' sent you a friend request.'
        );
    ELSIF (TG_OP = 'UPDATE' AND OLD.status = 'PENDING' AND NEW.status = 'ACCEPTED' AND NEW.requester_id <> NEW.addressee_id) THEN
        SELECT COALESCE(NULLIF(display_name, ''), username, 'Someone')
        INTO actor_name FROM public.profiles WHERE id = NEW.addressee_id;

        INSERT INTO public.notifications (user_id, actor_id, type, title, message)
        VALUES (
            NEW.requester_id,
            NEW.addressee_id,
            'FRIEND_REQUEST',
            'Friend Request Accepted',
            COALESCE(actor_name, 'Someone') || ' accepted your friend request.'
        );
    END IF;
    RETURN NEW;
END;
$$ LANGUAGE plpgsql SECURITY DEFINER;

DROP TRIGGER IF EXISTS on_friendship_notification ON public.friendships;
CREATE TRIGGER on_friendship_notification
    AFTER INSERT OR UPDATE ON public.friendships
    FOR EACH ROW EXECUTE FUNCTION public.handle_friendship_notification();

-- Notify post author on new like
CREATE OR REPLACE FUNCTION public.handle_like_notification()
RETURNS TRIGGER AS $$
DECLARE
    post_author UUID;
    actor_name TEXT;
BEGIN
    SELECT author_id INTO post_author FROM public.posts WHERE id = NEW.post_id;
    IF post_author IS NOT NULL AND post_author <> NEW.user_id THEN
        SELECT COALESCE(NULLIF(display_name, ''), username, 'Someone')
        INTO actor_name FROM public.profiles WHERE id = NEW.user_id;

        INSERT INTO public.notifications (user_id, actor_id, type, title, message)
        VALUES (
            post_author,
            NEW.user_id,
            'LIKE',
            'New Like',
            COALESCE(actor_name, 'Someone') || ' liked your post.'
        );
    END IF;
    RETURN NEW;
END;
$$ LANGUAGE plpgsql SECURITY DEFINER;

DROP TRIGGER IF EXISTS on_like_notification ON public.likes;
CREATE TRIGGER on_like_notification
    AFTER INSERT ON public.likes
    FOR EACH ROW EXECUTE FUNCTION public.handle_like_notification();

-- Notify post author on new comment
CREATE OR REPLACE FUNCTION public.handle_comment_notification()
RETURNS TRIGGER AS $$
DECLARE
    post_author UUID;
    actor_name TEXT;
BEGIN
    SELECT author_id INTO post_author FROM public.posts WHERE id = NEW.post_id;
    IF post_author IS NOT NULL AND post_author <> NEW.author_id THEN
        SELECT COALESCE(NULLIF(display_name, ''), username, 'Someone')
        INTO actor_name FROM public.profiles WHERE id = NEW.author_id;

        INSERT INTO public.notifications (user_id, actor_id, type, title, message)
        VALUES (
            post_author,
            NEW.author_id,
            'COMMENT',
            'New Comment',
            COALESCE(actor_name, 'Someone') || ' commented on your post.'
        );
    END IF;
    RETURN NEW;
END;
$$ LANGUAGE plpgsql SECURITY DEFINER;

DROP TRIGGER IF EXISTS on_comment_notification ON public.comments;
CREATE TRIGGER on_comment_notification
    AFTER INSERT ON public.comments
    FOR EACH ROW EXECUTE FUNCTION public.handle_comment_notification();

-- 8. Performance indexes for badge counts & profile lookups
CREATE INDEX IF NOT EXISTS idx_friendships_addressee_status ON public.friendships(addressee_id, status);
CREATE INDEX IF NOT EXISTS idx_friendships_requester_status ON public.friendships(requester_id, status);
CREATE INDEX IF NOT EXISTS idx_notifications_user_unread ON public.notifications(user_id, is_read);
CREATE INDEX IF NOT EXISTS idx_likes_user_post ON public.likes(user_id, post_id);
