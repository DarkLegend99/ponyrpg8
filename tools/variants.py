"""Правила видимости частей (зеркало PonyModel.visible из Java) — для предпросмотра."""
WINGED = ('pegasus', 'griffon')
MANE0 = {'forelock', 'forelock_side', 'forelock_curl_r', 'forelock_tip', 'mane_back', 'mane_neck_ridge',
         'mane_neck_flow_l', 'mane_neck_flow_r', 'mane_shoulder_tuft'}
TAIL0 = {'tail0_a', 'tail0_b', 'tail0_c', 'tail0_d', 'tail_strand_l', 'tail_strand_r'}


def visible(name, cfg, wings_out=False, casting=False):
    race = cfg.get('race', 'earth_pony'); ms = cfg.get('mane', 0); ts = cfg.get('tail', 0)
    es = cfg.get('eye', 0); acc = cfg.get('acc', 0); mark = cfg.get('mark', 0); female = cfg.get('female', False)
    griffon = race == 'griffon'; kirin = race == 'kirin'
    if name.startswith('mark_'): return int(name[5:]) == mark
    if name.startswith('spell_'): return casting
    if name.startswith('kirin_'):
        if not kirin: return False
        if name.startswith('kirin_crest'): return True
        if name.startswith('kirin_tail'): return ts == 0
        return ms == 0
    if '_talon_' in name: return griffon
    if name.endswith('_hoof'): return not griffon
    if name in ('muzzle', 'jaw'): return not griffon
    if name in ('eye_l_base', 'eye_r_base'): return es != 1
    if name in ('lash_l', 'lash_r'): return female
    if name in ('lid_l', 'lid_r'): return es == 2
    # грива: стиль 0 — набор по умолчанию, 1..5 — варианты
    if name in MANE0:
        if ms == 0: return True
        return ms != 4 and name in ('forelock', 'forelock_side') or (name == 'mane_back' and ms in (1, 2, 3, 5))
    if name in ('mane_cap', 'mane_side_l', 'mane_side_r'): return ms == 1
    if name == 'mane_lock_l': return ms in (2, 3)
    if name in ('mane_curl_l', 'mane_lock_r', 'mane_curl_r'): return ms == 3
    if name.startswith('mane_spike'): return ms == 4
    if name == 'mane_flow': return ms == 5
    # рога и прочее
    if name == 'horn_base': return race in ('unicorn', 'changeling', 'kirin')
    if name == 'horn_tip': return race in ('unicorn', 'changeling')
    if name == 'horn_small': return False
    if name in ('beak_up', 'beak_low'): return griffon
    if name in ('hat_brim', 'hat_crown'): return acc == 1
    if name in ('bow_c', 'bow_l', 'bow_r'): return acc == 2
    # хвосты
    plain = not griffon and not kirin
    if name in TAIL0: return ts == 0 and plain
    if name == 'tail1': return ts == 1 and plain
    if name == 'tail2': return ts == 2 and plain
    if name.startswith('tail3_'): return ts == 3 and plain
    if name.startswith('tail4_'): return ts == 4 and plain
    if name == 'tail_lion_rope': return griffon or kirin
    if name == 'tail_lion_tuft': return griffon
    # крылья
    if name.startswith('wing_f'): return race in WINGED and not wings_out
    if name.startswith('wing_s'): return race in WINGED and wings_out
    if name.startswith('bug_f'): return race == 'changeling' and not wings_out
    if name.startswith('bug_s'): return race == 'changeling' and wings_out
    return True
